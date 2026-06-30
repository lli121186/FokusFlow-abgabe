package ch.fokusflow.reflection.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class EventPublisher {
  private final KafkaTemplate<String, Object> kafka;
  private final ObjectMapper mapper = new ObjectMapper();
  private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

  public EventPublisher(KafkaTemplate<String,Object> k){this.kafka=k;}

  public void publish(String topic, Object payload){
    try {
      String json = mapper.writeValueAsString(payload);
      kafka.send(topic, json);
    } catch (JsonProcessingException e) {
      log.error("failed to serialize event payload for topic {}", topic, e);
      kafka.send(topic, String.valueOf(payload));
    }
  }
}
