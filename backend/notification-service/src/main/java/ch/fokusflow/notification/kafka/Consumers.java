package ch.fokusflow.notification.kafka;

import ch.fokusflow.notification.domain.Notification;
import ch.fokusflow.notification.domain.NotificationRepository;
import ch.fokusflow.notification.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.retry.annotation.Backoff;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

@Component
public class Consumers {
  private final NotificationService notificationService;
  private final NotificationRepository notificationRepo;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public Consumers(NotificationService notificationService, NotificationRepository notificationRepo) {
    this.notificationService = notificationService;
    this.notificationRepo = notificationRepo;
  }

  @RetryableTopic(attempts = "3", backoff = @Backoff(delay = 500, multiplier = 2.0))
  @KafkaListener(topics = {"focus.started", "focus.finished", "preferences.updated"}, groupId = "notification")
  public void handle(@Payload String eventJson, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
    try {
      FocusEventPayload event = objectMapper.readValue(eventJson, FocusEventPayload.class);
      switch (event.type()) {
        case "focus.started" -> {
          notificationService.handleFocusStarted(event);
          // Persist notification for audit trail
          Notification notification = new Notification();
          notification.setUserId(event.userId());
          notification.setKind("FOCUS_BLOCK_STARTED");
          notification.setPayload(new HashMap<>(event.data() != null ? event.data() : Map.of()));
          notification.setStatus("SENT");
          notification.setSentAt(OffsetDateTime.now());
          notification.setEventId(event.eventId());
          notification.setChannel("system");
          notificationRepo.save(notification);
        }
        case "focus.finished" -> {
          notificationService.handleFocusFinished(event);
          // Persist notification for audit trail
          Notification notification = new Notification();
          notification.setUserId(event.userId());
          notification.setKind("FOCUS_BLOCK_FINISHED");
          notification.setPayload(new HashMap<>(event.data() != null ? event.data() : Map.of()));
          notification.setStatus("SENT");
          notification.setSentAt(OffsetDateTime.now());
          notification.setEventId(event.eventId());
          notification.setChannel("system");
          notificationRepo.save(notification);
        }
        case "preferences.updated" -> System.out.println("[NOTIFY] Preferences updated: " + event);
        default -> System.out.println("[NOTIFY] Ignoring unknown event type: " + event.type());
      }
    } catch (Exception e) {
      System.err.println("[NOTIFY] Error processing event: " + e.getMessage());
      throw new RuntimeException(e); // let retry/DLT handle it
    }
  }

  // Missed focus blocks
  @RetryableTopic(attempts = "3", backoff = @Backoff(delay = 500, multiplier = 2.0))
  @KafkaListener(topics = {"focus.missed"}, groupId = "notification")
  public void handleFocusMissed(@Payload String eventJson, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
    try {
      Map<String,Object> event = objectMapper.readValue(eventJson, Map.class);
      notificationService.handleFocusMissed(event);
    } catch (Exception e) {
      System.err.println("[NOTIFY] Error processing focus.missed event: " + e.getMessage());
      throw new RuntimeException(e); // bubble up for retry/DLT
    }
  }

  // Reminder für nicht gestartete Fokusblöcke
  @RetryableTopic(attempts = "3", backoff = @Backoff(delay = 500, multiplier = 2.0))
  @KafkaListener(topics = {"focusblock.reminder"}, groupId = "notification")
  public void handleFocusBlockReminder(@Payload String eventJson, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
    try {
      Map<String,Object> event = objectMapper.readValue(eventJson, Map.class);
      notificationService.handleFocusBlockReminder(event);
    } catch (Exception e) {
      System.err.println("[NOTIFY] Error processing focusblock.reminder event: " + e.getMessage());
      throw new RuntimeException(e); // bubble up for retry/DLT
    }
  }

  @DltHandler
  public void deadLetter(@Payload String raw, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
    System.err.println("[NOTIFY] Routed to DLT from topic=" + topic + " payload=" + raw);
  }
}
