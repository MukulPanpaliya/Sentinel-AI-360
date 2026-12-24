package dev.sentinel.sentinel;
import dev.sentinel.common.*;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.util.*;
import java.util.concurrent.*;
import java.time.Instant;

@Service
public class ServiceMonitor {
 private final Map<String,RestClient> clients;
 private final Map<String,Map<String,Object>> statuses=new ConcurrentHashMap<>();
 private final IncidentStore store;
 private final String labKey,brokers;
 public ServiceMonitor(IncidentStore store,@Value("${services.order}") String order,@Value("${services.inventory}") String inventory,
  @Value("${services.payment}") String payment,@Value("${lab.key}") String labKey,@Value("${spring.kafka.bootstrap-servers}") String brokers){
  this.store=store;this.labKey=labKey;this.brokers=brokers;
  clients=Map.of("order",HttpClients.at(order),"inventory",HttpClients.at(inventory),"payment",HttpClients.at(payment));
 }
 public boolean labService(String service){return clients.containsKey(service);}
 public Set<String> services(){return clients.keySet();}
 public List<Map<String,Object>> snapshots(){
  return List.of("order","inventory","payment","kafka").stream().map(s->statuses.getOrDefault(s,Map.of("service",s,"status","UNKNOWN","mode","UNKNOWN","checkedAt","Never"))).toList();
 }
 @Scheduled(initialDelay=15000,fixedDelay=5000)
 public void poll(){
  for(String service:List.of("order","inventory","payment","kafka")){
   var snapshot=check(service);var previous=statuses.get(service);
   if(!"UP".equals(snapshot.get("status"))&&(previous==null||!Objects.equals(previous.get("status"),snapshot.get("status")))){
    store.record(FailureEvent.of(service,"HEALTH_CHECK","monitor",String.valueOf(snapshot.get("reason"))));
   }
   statuses.put(service,snapshot);
  }
 }
 public Map<String,Object> check(String service){
  long start=System.nanoTime();
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("service",service);result.put("checkedAt",Instant.now().toString());
  try{
   if("kafka".equals(service)){
    AdminClient admin=AdminClient.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG,brokers,"request.timeout.ms",1500,"default.api.timeout.ms",1500));
    try {if(admin.describeCluster().nodes().get(2,TimeUnit.SECONDS).isEmpty())throw new IllegalStateException("No brokers");}
    finally {admin.close(java.time.Duration.ofSeconds(1));}
    result.put("status","UP");result.put("mode","NORMAL");result.put("reason","Broker reachable");
   }else{
    Map<?,?> health=clients.get(service).get().uri("/internal/health").retrieve().body(Map.class);
    if(health==null)throw new IllegalStateException("Empty health response");
    result.put("status",String.valueOf(health.get("status")));result.put("mode",String.valueOf(health.get("mode")));
    result.put("reason",health.containsKey("reason")?health.get("reason"):"Health endpoint reports "+health.get("status")+" ("+health.get("mode")+")");
   }
  }catch(Exception e){result.put("status","DOWN");result.put("mode","UNKNOWN");result.put("reason","Health check failed: "+e.getClass().getSimpleName());}
  result.put("latencyMs",(System.nanoTime()-start)/1_000_000);
  return result;
 }
 public Map<?,?> setMode(String service,FaultSwitch.Mode mode){
  if(!labService(service))throw new IllegalArgumentException("Unknown lab service");
  return clients.get(service).post().uri("/internal/fault").header("X-Lab-Key",labKey).body(Map.of("mode",mode.name())).retrieve().body(Map.class);
 }
}
