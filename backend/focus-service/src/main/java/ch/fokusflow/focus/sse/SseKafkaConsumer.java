package ch.fokusflow.focus.sse;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Consumes Kafka focus events and broadcasts them to SSE clients.
 * This bridges the async Kafka event stream with the synchronous SSE connections.
 */
@Component
public class SseKafkaConsumer {
    private static final Logger log = LoggerFactory.getLogger(SseKafkaConsumer.class);
    
    private final SseConnectionManager connectionManager;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public SseKafkaConsumer(SseConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }
    
    @KafkaListener(topics = "focus.created", groupId = "sse-focus-events")
    public void handleFocusCreated(String message) {
        try {
            Map<String, Object> event = parseEvent(message);
            UUID userId = extractUserId(event);
            
            if (userId != null) {
                connectionManager.sendToUser(userId, "focus.created", event);
                log.debug("[SSE-Kafka] Sent focus.created to user {}", userId);
            }
        } catch (Exception e) {
            log.error("[SSE-Kafka] Error processing focus.created event", e);
        }
    }
    
    @KafkaListener(topics = "focus.updated", groupId = "sse-focus-events")
    public void handleFocusUpdated(String message) {
        try {
            Map<String, Object> event = parseEvent(message);
            UUID userId = extractUserId(event);
            
            if (userId != null) {
                connectionManager.sendToUser(userId, "focus.updated", event);
                log.debug("[SSE-Kafka] Sent focus.updated to user {}", userId);
            }
        } catch (Exception e) {
            log.error("[SSE-Kafka] Error processing focus.updated event", e);
        }
    }
    
    @KafkaListener(topics = "focus.deleted", groupId = "sse-focus-events")
    public void handleFocusDeleted(String message) {
        try {
            Map<String, Object> event = parseEvent(message);
            UUID userId = extractUserId(event);
            
            if (userId != null) {
                connectionManager.sendToUser(userId, "focus.deleted", event);
                log.debug("[SSE-Kafka] Sent focus.deleted to user {}", userId);
            }
        } catch (Exception e) {
            log.error("[SSE-Kafka] Error processing focus.deleted event", e);
        }
    }
    
    @KafkaListener(topics = "focus.started", groupId = "sse-focus-events")
    public void handleFocusStarted(String message) {
        try {
            Map<String, Object> event = parseEvent(message);
            UUID userId = extractUserId(event);
            
            if (userId != null) {
                connectionManager.sendToUser(userId, "focus.started", event);
                log.debug("[SSE-Kafka] Sent focus.started to user {}", userId);
            }
        } catch (Exception e) {
            log.error("[SSE-Kafka] Error processing focus.started event", e);
        }
    }
    
    @KafkaListener(topics = "focus.finished", groupId = "sse-focus-events")
    public void handleFocusFinished(String message) {
        try {
            Map<String, Object> event = parseEvent(message);
            UUID userId = extractUserId(event);
            
            if (userId != null) {
                connectionManager.sendToUser(userId, "focus.finished", event);
                log.debug("[SSE-Kafka] Sent focus.finished to user {}", userId);
            }
        } catch (Exception e) {
            log.error("[SSE-Kafka] Error processing focus.finished event", e);
        }
    }
    
    private Map<String, Object> parseEvent(String message) throws Exception {
        return objectMapper.readValue(message, Map.class);
    }
    
    private UUID extractUserId(Map<String, Object> event) {
        try {
            Object userIdObj = event.get("userId");
            if (userIdObj instanceof String) {
                return UUID.fromString((String) userIdObj);
            }
            return null;
        } catch (Exception e) {
            log.warn("[SSE-Kafka] Failed to extract userId from event", e);
            return null;
        }
    }
}
