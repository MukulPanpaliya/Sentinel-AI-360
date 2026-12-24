package dev.sentinel.sentinel;
import dev.sentinel.common.FailureEvent;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.containers.PostgreSQLContainer;
import static org.assertj.core.api.Assertions.assertThat;
@Testcontainers(disabledWithoutDocker=true)
class IncidentStoreIntegrationTest {
 @Container static PostgreSQLContainer<?> pg=new PostgreSQLContainer<>("postgres:16-alpine");
 @Test void duplicateEventsAreIdempotentAndIncidentAggregates(){
  var ds=new DriverManagerDataSource(pg.getJdbcUrl(),pg.getUsername(),pg.getPassword());
  new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(ds);
  var store=new IncidentStore(new JdbcTemplate(ds));var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
  var e=FailureEvent.of("payment","HTTP_503","order-1","failure");
  Boolean first=tx.execute(s->store.record(e));
  assertThat(first).isTrue();
  Boolean duplicate=tx.execute(s->store.record(e));
  assertThat(duplicate).isFalse();
  Boolean next=tx.execute(s->store.record(FailureEvent.of("payment","HTTP_503","order-2","failure")));
  assertThat(next).isTrue();
  assertThat(store.list()).hasSize(1);
  assertThat(((Number)store.list().getFirst().get("event_count")).intValue()).isEqualTo(2);
 }
}
