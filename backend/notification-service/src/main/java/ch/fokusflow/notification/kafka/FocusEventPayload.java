package ch.fokusflow.notification.kafka;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Lightweight copy of the focus-service event envelope so the notification-service
 * can deserialize Kafka messages without introducing a new shared module.
 */
public record FocusEventPayload(
    String type,
    UUID eventId,
    OffsetDateTime at,
    UUID userId,
    UUID blockId,
    Map<String, Object> data
) {}
