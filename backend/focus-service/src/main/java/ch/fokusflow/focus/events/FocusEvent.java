package ch.fokusflow.focus.events;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public record FocusEvent(String type, UUID eventId, OffsetDateTime at, UUID userId, UUID blockId, Map<String,Object> data) {}
