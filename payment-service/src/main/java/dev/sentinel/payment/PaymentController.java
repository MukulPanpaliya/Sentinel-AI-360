package dev.sentinel.payment;
import dev.sentinel.common.FaultSwitch;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.*;
@RestController
@RequestMapping("/internal/payment")
public class PaymentController {
 private final JdbcTemplate db;private final FaultSwitch fault;
 public PaymentController(JdbcTemplate db,FaultSwitch fault){this.db=db;this.fault=fault;}
 @PostMapping("/charge")
 public Map<String,Object> charge(@RequestBody Charge r){
  if(r.orderId()==null||r.amountCents()<=0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid charge");
  fault.check(r.orderId().toString());
  db.update("INSERT INTO payments(order_id,amount_cents,status) VALUES (?,?,'PAID') ON CONFLICT DO NOTHING",r.orderId(),r.amountCents());
  var row=db.queryForMap("SELECT amount_cents,status FROM payments WHERE order_id=?",r.orderId());
  if(((Number)row.get("amount_cents")).longValue()!=r.amountCents())throw new ResponseStatusException(HttpStatus.CONFLICT,"Order ID already used");
  return Map.of("status",row.get("status"),"simulation",true);
 }
 record Charge(UUID orderId,long amountCents){}
}
