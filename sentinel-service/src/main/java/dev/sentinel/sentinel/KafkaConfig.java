package dev.sentinel.sentinel;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.context.annotation.*;
import org.springframework.util.backoff.FixedBackOff;
@Configuration
public class KafkaConfig {
 @Bean NewTopic failures(){return TopicBuilder.name("sentinel.failures").partitions(3).replicas(1).build();}
 @Bean NewTopic deadLetters(){return TopicBuilder.name("sentinel.failures.DLT").partitions(3).replicas(1).build();}
 @Bean DefaultErrorHandler handler(KafkaTemplate<String,String> template){
  var recoverer=new DeadLetterPublishingRecoverer(template);
  recoverer.setFailIfSendResultIsError(true);
  return new DefaultErrorHandler(recoverer,new FixedBackOff(1000L,3L));
 }
}
