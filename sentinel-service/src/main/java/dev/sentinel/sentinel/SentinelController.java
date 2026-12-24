package dev.sentinel.sentinel;
import dev.sentinel.common.FaultSwitch;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.security.Principal;

@RestController
@RequestMapping("/api/sentinel")
public class SentinelController {
 private final ServiceMonitor monitor;private final IncidentStore store;private final Investigator investigator;
 public SentinelController(ServiceMonitor monitor,IncidentStore store,Investigator investigator){this.monitor=monitor;this.store=store;this.investigator=investigator;}
 @GetMapping("/overview")
 public Map<String,Object> overview(){return Map.of("services",monitor.snapshots(),"incidents",store.list(),"counts",store.counts());}
 @GetMapping("/incidents/{id}")
 public Map<String,Object> detail(@PathVariable UUID id){return Map.of("incident",store.get(id),"events",store.events(id),"audit",store.audit(id));}
 @PostMapping("/faults")
 public Map<?,?> fault(@RequestHeader("X-Lab-Request") String header,@RequestBody FaultRequest request){
  guard(header);
  if(request.service==null||!monitor.labService(request.service)||request.mode==null||request.mode==FaultSwitch.Mode.NORMAL)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a known service and ERROR or LATENCY");
  try{return monitor.setMode(request.service,request.mode);}
  catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Service could not accept fault request");}
 }
 @PostMapping("/incidents/{id}/investigate")
 public Map<String,Object> investigate(@PathVariable UUID id,@RequestHeader("X-Lab-Request") String header){guard(header);return investigator.investigate(id);}
 @PostMapping("/incidents/{id}/recover")
 public Map<String,Object> recover(@PathVariable UUID id,@RequestHeader("X-Lab-Request") String header,Principal user){
  guard(header);
  var incident=store.get(id);String service=String.valueOf(incident.get("service"));
  if(!store.claim(id))throw new ResponseStatusException(HttpStatus.CONFLICT,"Incident is not OPEN");
  boolean success=false;String detail;
  try{
   if(monitor.labService(service))monitor.setMode(service,FaultSwitch.Mode.NORMAL);
   var state=monitor.check(service);success="UP".equals(state.get("status"));
   if("order".equals(service)&&success){
    success="UP".equals(monitor.check("payment").get("status"))&&"UP".equals(monitor.check("inventory").get("status"));
   }
   detail=success?"Health check passed. No historical orders were replayed.":"Health or dependency verification failed; investigate before retrying.";
  }catch(Exception e){detail="Recovery not verified: "+e.getClass().getSimpleName();}
  store.complete(id,user.getName(),success,detail);
  return Map.of("verified",success,"detail",detail,"incident",store.get(id));
 }
 // Mandatory non-simple request header protects local Basic-auth mutations from cross-origin form posts.
 private void guard(String header){if(!"sentinel-ui".equals(header))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invalid lab request header");}
 record FaultRequest(String service,FaultSwitch.Mode mode){}
}
