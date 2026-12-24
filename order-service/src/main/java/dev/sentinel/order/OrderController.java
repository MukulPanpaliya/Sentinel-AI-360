package dev.sentinel.order;
import dev.sentinel.common.*;
import io.github.resilience4j.circuitbreaker.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
 private final JdbcTemplate db;private final FaultSwitch fault;private final Outbox outbox;
 private final RestClient inventory,payment;
 private final CircuitBreaker inventoryBreaker=breaker("inventory"),paymentBreaker=breaker("payment");
 private static final Map<String,Long> PRICES=Map.of("LAPTOP",75000L,"HEADPHONES",5000L,"KEYBOARD",3000L);
 public OrderController(JdbcTemplate db,FaultSwitch fault,Outbox outbox,
  @Value("${services.inventory}") String inventory,@Value("${services.payment}") String payment){
  this.db=db;this.fault=fault;this.outbox=outbox;this.inventory=HttpClients.at(inventory);this.payment=HttpClients.at(payment);
 }
 private static CircuitBreaker breaker(String name){return CircuitBreaker.of(name,CircuitBreakerConfig.custom()
  .slidingWindowSize(4).minimumNumberOfCalls(2).failureRateThreshold(50).waitDurationInOpenState(Duration.ofSeconds(10))
  .permittedNumberOfCallsInHalfOpenState(2).build());}
 @GetMapping public List<Map<String,Object>> list(){return db.queryForList("SELECT * FROM orders ORDER BY created_at DESC LIMIT 20");}
 @GetMapping("/breakers") public Map<String,String> breakers(){return Map.of("inventory",inventoryBreaker.getState().name(),"payment",paymentBreaker.getState().name());}
 @PostMapping
 public Map<String,Object> create(@RequestBody OrderRequest request){
  if(request.id()==null||request.sku()==null||!PRICES.containsKey(request.sku())||request.quantity()<1||request.quantity()>10)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Provide id, a known SKU and quantity 1–10");
  UUID id=request.id();fault.check(id.toString());
  int inserted=db.update("INSERT INTO orders(id,sku,quantity,status) VALUES (?,?,?,'PROCESSING') ON CONFLICT DO NOTHING",id,request.sku(),request.quantity());
  if(inserted==0){
   var existing=lookup(id);
   if(!request.sku().equals(existing.get("sku"))||request.quantity()!=((Number)existing.get("quantity")).intValue())throw new ResponseStatusException(HttpStatus.CONFLICT,"Order ID reused with different payload");
   return existing;
  }
  String step="inventory";
  try{
   Map<?,?> result=inventoryBreaker.executeSupplier(()->inventory.post().uri("/internal/inventory/reserve")
     .body(Map.of("orderId",id,"sku",request.sku(),"quantity",request.quantity())).retrieve().body(Map.class));
   if(result==null||!"RESERVED".equals(result.get("status")))return finish(id,"REJECTED","Stock unavailable");
   step="payment";
   Map<?,?> paid=paymentBreaker.executeSupplier(()->payment.post().uri("/internal/payment/charge")
     .body(Map.of("orderId",id,"amountCents",PRICES.get(request.sku())*request.quantity())).retrieve().body(Map.class));
   if(paid!=null&&"PAID".equals(paid.get("status")))return finish(id,"COMPLETED","Simulated payment accepted");
   return finish(id,"REVIEW_REQUIRED","Payment result uncertain");
  } catch(Exception e){
   String kind=e instanceof CallNotPermittedException?"CIRCUIT_OPEN":e instanceof ResourceAccessException?"TIMEOUT_OR_NETWORK":"DOWNSTREAM_ERROR";
   outbox.append(FailureEvent.of("order",kind,id.toString(),"Downstream "+step+" failed: "+e.getClass().getSimpleName()));
   // Only release a known reservation if payment did not run (open breaker or controlled HTTP 503).
   boolean safeToRelease="payment".equals(step)&&(e instanceof CallNotPermittedException ||
     e instanceof HttpServerErrorException.ServiceUnavailable);
   if(safeToRelease){
    try{inventory.post().uri("/internal/inventory/release/{id}",id).retrieve().toBodilessEntity();return finish(id,"FAILED","Payment unavailable; stock released");}
    catch(Exception ignored){return finish(id,"REVIEW_REQUIRED","Stock compensation failed");}
   }
   return finish(id,"REVIEW_REQUIRED","Uncertain downstream result; reconcile before retry");
  }
 }
 private Map<String,Object> finish(UUID id,String status,String detail){db.update("UPDATE orders SET status=?,detail=? WHERE id=?",status,detail,id);return lookup(id);}
 private Map<String,Object> lookup(UUID id){return db.queryForMap("SELECT * FROM orders WHERE id=?",id);}
 record OrderRequest(UUID id,String sku,int quantity){}
}
