package ch.fokusflow.focus.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class EventPublisher {
  private final KafkaTemplate<String, Object> kafka;
  private final ObjectMapper mapper = new ObjectMapper();
  public EventPublisher(KafkaTemplate<String, Object> kafka){ this.kafka = kafka; }
  public void publish(String topic, Object payload){
    try {
      String json = mapper.writeValueAsString(payload);
      // send asynchronously and swallow send errors so the HTTP request/transaction isn't rolled back
      kafka.send(topic, json).whenComplete((result, ex) -> {
        if (ex != null) {
          System.err.println("[EventPublisher] Failed to send event to kafka: " + ex.getMessage());
        }
      });
    } catch (JsonProcessingException e) {
      try {
        kafka.send(topic, payload.toString()).whenComplete((result, ex) -> {
          if (ex != null) {
            System.err.println("[EventPublisher] Failed to send fallback event to kafka: " + ex.getMessage());
          }
        });
      } catch (Exception ex) {
        System.err.println("[EventPublisher] Kafka send failed: " + ex.getMessage());
      }
    } catch (Exception e) {
      // last-resort: log and swallow to avoid affecting request processing
      System.err.println("[EventPublisher] Unexpected error while publishing event: " + e.getMessage());
    }
  }
}
