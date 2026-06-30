package ch.fokusflow.focus.sse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Manages SSE connections with backpressure and per-user connection limits.
 */
@Service
public class SseConnectionManager {
    private static final Logger log = LoggerFactory.getLogger(SseConnectionManager.class);
    private static final long SSE_TIMEOUT = 30 * 60 * 1000L; // 30 minutes
    private static final int MAX_CONNECTIONS_PER_USER = 5;

    // userId -> Set of emitters
    private final Map<UUID, CopyOnWriteArraySet<SseEmitter>> userEmitters = new ConcurrentHashMap<>();
    
    /**
     * Register a new SSE connection for a user.
     * Returns null if user has exceeded connection limit.
     */
    public SseEmitter createEmitter(UUID userId) {
        CopyOnWriteArraySet<SseEmitter> emitters = userEmitters.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>());

        // Evict oldest connection when limit is reached (handles rapid browser reconnects)
        if (emitters.size() >= MAX_CONNECTIONS_PER_USER) {
            SseEmitter oldest = emitters.iterator().next();
            emitters.remove(oldest);
            try { oldest.complete(); } catch (Exception ignored) {}
            log.info("[SSE] Evicted oldest connection for user {} to make room for new one", userId);
        }
        
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT);
        emitters.add(emitter);
        
        log.info("[SSE] Created emitter for user {}. Total connections: {}", userId, emitters.size());
        
        // Setup cleanup callbacks
        emitter.onCompletion(() -> {
            emitters.remove(emitter);
            log.info("[SSE] Emitter completed for user {}. Remaining: {}", userId, emitters.size());
            cleanupUserIfNoConnections(userId);
        });
        
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            log.info("[SSE] Emitter timed out for user {}. Remaining: {}", userId, emitters.size());
            cleanupUserIfNoConnections(userId);
        });
        
        emitter.onError((ex) -> {
            emitters.remove(emitter);
            log.warn("[SSE] Emitter error for user {}: {}. Remaining: {}", userId, ex.getMessage(), emitters.size());
            cleanupUserIfNoConnections(userId);
        });
        
        return emitter;
    }
    
    /**
     * Send an event to all connections for a specific user.
     * Uses backpressure: drops event if send fails.
     */
    public void sendToUser(UUID userId, String eventName, Object data) {
        CopyOnWriteArraySet<SseEmitter> emitters = userEmitters.get(userId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data)
                    .reconnectTime(5000L));
            } catch (IOException e) {
                log.warn("[SSE] Failed to send event {} to user {}: {}. Removing emitter.", eventName, userId, e.getMessage());
                emitters.remove(emitter);
                emitter.completeWithError(e);
            }
        }
    }
    
    /**
     * Broadcast an event to all connected users.
     */
    public void broadcastToAll(String eventName, Object data) {
        userEmitters.forEach((userId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event()
                        .name(eventName)
                        .data(data)
                        .reconnectTime(5000L));
                } catch (IOException e) {
                    log.warn("[SSE] Failed to broadcast event {} to user {}: {}. Removing emitter.", eventName, userId, e.getMessage());
                    emitters.remove(emitter);
                    emitter.completeWithError(e);
                }
            }
        });
    }
    
    /**
     * Get the total number of active connections.
     */
    public int getTotalConnections() {
        return userEmitters.values().stream().mapToInt(CopyOnWriteArraySet::size).sum();
    }
    
    /**
     * Get connection count for a specific user.
     */
    public int getUserConnectionCount(UUID userId) {
        CopyOnWriteArraySet<SseEmitter> emitters = userEmitters.get(userId);
        return emitters != null ? emitters.size() : 0;
    }
    
    private void cleanupUserIfNoConnections(UUID userId) {
        CopyOnWriteArraySet<SseEmitter> emitters = userEmitters.get(userId);
        if (emitters != null && emitters.isEmpty()) {
            userEmitters.remove(userId);
            log.debug("[SSE] Cleaned up empty emitter set for user {}", userId);
        }
    }
}
