package dev.sentinel.sentinel;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import java.util.*;
class InvestigatorTest {
 @Test void kafkaOutageHasTargetedAdvice(){assertThat(Investigator.rule("kafka",List.of())).contains("Broker health check failed","outbox");}
 @Test void controlledFaultDoesNotClaimActualDatabaseOutage(){assertThat(Investigator.rule("payment",List.of(Map.of("message","Controlled ERROR fault enabled")))).contains("controlled lab fault","manual reconciliation");}
 @Test void unknownCauseAcknowledgesUncertainty(){assertThat(Investigator.rule("order",List.of())).contains("not yet confirmed");}
}
