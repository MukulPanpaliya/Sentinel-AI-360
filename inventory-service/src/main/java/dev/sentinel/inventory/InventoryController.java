package dev.sentinel.inventory;
import dev.sentinel.common.FaultSwitch;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;

@RestController
@RequestMapping("/internal/inventory")
public class InventoryController {
 private final JdbcTemplate db;
 private final FaultSwitch fault;
 private final TransactionTemplate tx;
 public InventoryController(JdbcTemplate db,FaultSwitch fault,TransactionTemplate tx){this.db=db;this.fault=fault;this.tx=tx;}
 @PostMapping("/reserve")
 public Map<String,Object> reserve(@RequestBody Reservation request){
  validate(request);fault.check(request.orderId().toString());return tx.execute(status->reserveLocked(request));
 }
 private Map<String,Object> reserveLocked(Reservation r){
  // Claim by order id first, ensuring concurrent duplicates wait on PostgreSQL's unique constraint.
  int inserted=db.update("INSERT INTO reservations(order_id,sku,quantity,status) VALUES (?,?,?,'PENDING') ON CONFLICT DO NOTHING",r.orderId(),r.sku(),r.quantity());
  if(inserted==0){
   var old=db.queryForMap("SELECT sku,quantity,status FROM reservations WHERE order_id=?",r.orderId());
   if(!r.sku().equals(old.get("sku"))||r.quantity()!=((Number)old.get("quantity")).intValue()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Order ID already used");
   return Map.of("status",old.get("status"));
  }
  int changed=db.update("UPDATE stock SET quantity=quantity-? WHERE sku=? AND quantity>=?",r.quantity(),r.sku(),r.quantity());
  String status=changed==1?"RESERVED":"REJECTED";
  db.update("UPDATE reservations SET status=? WHERE order_id=?",status,r.orderId());
  return Map.of("status",status);
 }
 @PostMapping("/release/{id}")
 @Transactional
 public Map<String,Object> release(@PathVariable UUID id){
  List<Map<String,Object>> rows=db.queryForList("SELECT sku,quantity,status FROM reservations WHERE order_id=? FOR UPDATE",id);
  if(!rows.isEmpty()&&"RESERVED".equals(rows.getFirst().get("status"))){
   var row=rows.getFirst();
   db.update("UPDATE stock SET quantity=quantity+? WHERE sku=?",row.get("quantity"),row.get("sku"));
   db.update("UPDATE reservations SET status='RELEASED' WHERE order_id=?",id);
  }
  return Map.of("status","RELEASED");
 }
 private void validate(Reservation r){if(r.orderId()==null||r.sku()==null||r.quantity()<1||r.quantity()>10)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid reservation");}
 record Reservation(UUID orderId,String sku,int quantity){}
}
