package dev.sentinel.sentinel;
import dev.sentinel.common.FailureEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component
public class EventListener {
 private final ObjectMapper json;private final IncidentStore store;
 public EventListener(ObjectMapper json,IncidentStore store){this.json=json;this.store=store;}
 @KafkaListener(topics="sentinel.failures")
 public void consume(String payload) throws Exception{store.record(json.readValue(payload,FailureEvent.class));}
}
