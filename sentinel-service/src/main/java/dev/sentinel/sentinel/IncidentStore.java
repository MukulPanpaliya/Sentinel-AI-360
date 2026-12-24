package dev.sentinel.sentinel;
import dev.sentinel.common.FailureEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.sql.Timestamp;
import java.util.*;

@Service
public class IncidentStore {
 private final JdbcTemplate db;
 public IncidentStore(JdbcTemplate db){this.db=db;}
 @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
 public void reopenInterruptedRecoveries(){db.update("UPDATE incidents SET status='OPEN' WHERE status='RECOVERING'");}
 @Transactional
 public boolean record(FailureEvent e){
  if(e.eventId()==null||e.service()==null||e.type()==null||e.correlationId()==null||e.message()==null||e.occurredAt()==null)
    throw new IllegalArgumentException("Malformed failure event");
  int inserted=db.update("INSERT INTO failure_events(event_id,service,event_type,correlation_id,message,occurred_at) VALUES (?,?,?,?,?,?) ON CONFLICT DO NOTHING",
   e.eventId(),e.service(),e.type(),e.correlationId(),e.message(),Timestamp.from(e.occurredAt()));
  if(inserted==0)return false;
  UUID incident=db.queryForObject("""
   INSERT INTO incidents(id,service,status,title) VALUES (?,?,'OPEN',?)
   ON CONFLICT(service) WHERE status IN ('OPEN','RECOVERING')
   DO UPDATE SET event_count=incidents.event_count+1,last_seen_at=now(),title=EXCLUDED.title
   RETURNING id
   """,UUID.class,UUID.randomUUID(),e.service(),e.message());
  db.update("UPDATE failure_events SET incident_id=? WHERE event_id=?",incident,e.eventId());
  return true;
 }
 public List<Map<String,Object>> list(){return db.queryForList("SELECT * FROM incidents ORDER BY last_seen_at DESC LIMIT 100");}
 public Map<String,Object> get(UUID id){
  var rows=db.queryForList("SELECT * FROM incidents WHERE id=?",id);
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Incident not found");
  return rows.getFirst();
 }
 public List<Map<String,Object>> events(UUID id){get(id);return db.queryForList("SELECT * FROM failure_events WHERE incident_id=? ORDER BY occurred_at DESC LIMIT 50",id);}
 public List<Map<String,Object>> audit(UUID id){get(id);return db.queryForList("SELECT * FROM recovery_audit WHERE incident_id=? ORDER BY created_at DESC",id);}
 public Map<String,Object> counts(){return db.queryForMap("SELECT count(*) FILTER (WHERE status!='RESOLVED') AS active,count(*) FILTER (WHERE status='RESOLVED') AS resolved,(SELECT count(*) FROM failure_events) AS events FROM incidents");}
 public boolean claim(UUID id){return db.update("UPDATE incidents SET status='RECOVERING' WHERE id=? AND status='OPEN'",id)==1;}
 @Transactional
 public void complete(UUID id,String actor,boolean success,String detail){
  db.update("UPDATE incidents SET status=?,resolved_at=CASE WHEN ? THEN now() ELSE NULL END WHERE id=? AND status='RECOVERING'",
   success?"RESOLVED":"OPEN",success,id);
  db.update("INSERT INTO recovery_audit(id,incident_id,actor,result,detail) VALUES (?,?,?,?,?)",UUID.randomUUID(),id,actor,success?"VERIFIED":"NOT_VERIFIED",detail);
 }
}
