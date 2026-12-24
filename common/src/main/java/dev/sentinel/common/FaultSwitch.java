package dev.sentinel.common;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class FaultSwitch {
    public enum Mode { NORMAL, ERROR, LATENCY }
    private final AtomicReference<Mode> mode = new AtomicReference<>(Mode.NORMAL);
    private final Outbox outbox;
    private final String service;
    private final String key;
    public FaultSwitch(Outbox outbox,@Value("${spring.application.name}") String service,@Value("${lab.key}") String key) {
        this.outbox=outbox;this.service=service;this.key=key;
    }
    public void authenticate(String candidate) {
        if(candidate==null || !MessageDigest.isEqual(key.getBytes(StandardCharsets.UTF_8),candidate.getBytes(StandardCharsets.UTF_8)))
          throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Invalid lab key");
    }
    public Map<String,String> status() {
        Mode m=mode.get();
        return Map.of("service",service,"mode",m.name(),"status",m==Mode.NORMAL?"UP":m==Mode.ERROR?"DOWN":"DEGRADED");
    }
    public Map<String,String> change(Mode selected) {
        // Publish evidence from an actual state transition, not a fabricated AI conclusion.
        if(selected!=Mode.NORMAL && mode.get()!=selected)
            outbox.append(FailureEvent.of(service,"CONTROLLED_FAULT","lab","Controlled "+selected+" fault enabled"));
        mode.set(selected);
        return status();
    }
    public void check(String correlation) {
        Mode m=mode.get();
        if(m==Mode.ERROR) {
            outbox.append(FailureEvent.of(service,"HTTP_503",correlation,"Controlled error: operation unavailable"));
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Controlled service failure");
        }
        if(m==Mode.LATENCY) {
            outbox.append(FailureEvent.of(service,"SLOW_REQUEST",correlation,"Controlled latency: request delayed 3000ms"));
            try {Thread.sleep(3000);} catch(InterruptedException e) {Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Interrupted");}
        }
    }
}
