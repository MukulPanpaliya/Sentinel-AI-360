package dev.sentinel.common;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.Map;
@RestController
@RequestMapping("/internal")
public class LabController {
    private final FaultSwitch fault;
    private final JdbcTemplate db;
    public LabController(FaultSwitch fault,JdbcTemplate db){this.fault=fault;this.db=db;}
    @GetMapping("/health")
    public Map<String,String> health() {
        try {db.queryForObject("SELECT 1",Integer.class);return fault.status();}
        catch (Exception e) {return Map.of("service",fault.status().get("service"),"mode","UNKNOWN","status","DOWN","reason","Database unavailable");}
    }
    @PostMapping("/fault")
    public Map<String,String> change(@RequestHeader("X-Lab-Key") String key,@RequestBody FaultRequest request) {
        fault.authenticate(key);if(request.mode()==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Mode is required");return fault.change(request.mode());
    }
    record FaultRequest(FaultSwitch.Mode mode){}
}
