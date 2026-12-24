package dev.sentinel.common;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.concurrent.TimeUnit;
import java.util.UUID;

@Component
public class Outbox {
    private final JdbcTemplate db;
    private final KafkaTemplate<String,String> kafka;
    private final ObjectMapper json;
    private final Logger log = LoggerFactory.getLogger(getClass());
    public Outbox(JdbcTemplate db,KafkaTemplate<String,String> kafka,ObjectMapper json) {
        this.db=db; this.kafka=kafka; this.json=json;
    }
    public void append(FailureEvent event) {
        try {
            db.update("INSERT INTO outbox(id, event_key, payload) VALUES (?,?,?)",event.eventId(),event.service(),json.writeValueAsString(event));
            log.warn("failure_event service={} correlation={} type={}",event.service(),event.correlationId(),event.type());
        } catch (Exception e) { throw new IllegalStateException("Could not persist failure event", e); }
    }
    // At-least-once: a crash after broker acknowledgement but before delete may resend.
    // The consumer deduplicates by eventId. Single publisher per business service in this local lab.
    @Scheduled(fixedDelay=2000)
    public void publish() {
        try {
            var rows=db.query("SELECT id,event_key,payload FROM outbox ORDER BY created_at LIMIT 20",
                (rs,n)->new Entry(rs.getObject("id",UUID.class),rs.getString("event_key"),rs.getString("payload")));
            for (var row:rows) {
                kafka.send("sentinel.failures",row.key,row.payload).get(3,TimeUnit.SECONDS);
                db.update("DELETE FROM outbox WHERE id=?",row.id);
            }
        } catch (Exception e) {
            log.debug("Outbox retry pending: {}",e.getClass().getSimpleName());
        }
    }
    record Entry(UUID id,String key,String payload){}
}
