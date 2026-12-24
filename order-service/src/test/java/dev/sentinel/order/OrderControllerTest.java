package dev.sentinel.order;
import dev.sentinel.common.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
class OrderControllerTest {
 @Test void invalidInputNeverTouchesDatabase(){
  var db=mock(JdbcTemplate.class);var fault=mock(FaultSwitch.class);
  var controller=new OrderController(db,fault,mock(Outbox.class),"http://localhost:8082","http://localhost:8083");
  assertThatThrownBy(()->controller.create(new OrderController.OrderRequest(UUID.randomUUID(),"INVALID",1))).isInstanceOf(ResponseStatusException.class);
  verifyNoInteractions(db);
 }
 @Test void idempotencyKeyReturnsPreviouslyCompletedOrder(){
  var db=mock(JdbcTemplate.class);var fault=mock(FaultSwitch.class);
  var controller=new OrderController(db,fault,mock(Outbox.class),"http://localhost:8082","http://localhost:8083");
  UUID id=UUID.randomUUID();Map<String,Object> row=Map.of("id",id,"sku","LAPTOP","quantity",1,"status","COMPLETED");
  when(db.update("INSERT INTO orders(id,sku,quantity,status) VALUES (?,?,?,'PROCESSING') ON CONFLICT DO NOTHING",id,"LAPTOP",1)).thenReturn(0);
  when(db.queryForMap("SELECT * FROM orders WHERE id=?",id)).thenReturn(row);
  assertThat(controller.create(new OrderController.OrderRequest(id,"LAPTOP",1))).isEqualTo(row);
 }
}
