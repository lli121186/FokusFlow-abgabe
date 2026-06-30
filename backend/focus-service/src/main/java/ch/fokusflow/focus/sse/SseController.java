package ch.fokusflow.focus.sse;

import ch.fokusflow.common.security.AuthenticationFacade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

/**
 * SSE endpoint for real-time focus block updates.
 * Requires JWT authentication via common-security module.
 */
@RestController
@RequestMapping("/api/v1/focus-blocks")
public class SseController {
    private static final Logger log = LoggerFactory.getLogger(SseController.class);
    
    private final SseConnectionManager connectionManager;
    private final AuthenticationFacade authFacade;
    
    public SseController(SseConnectionManager connectionManager, AuthenticationFacade authFacade) {
        this.connectionManager = connectionManager;
        this.authFacade = authFacade;
    }
    
    /**
     * SSE endpoint: GET /api/v1/focus-blocks/stream
     * Opens a persistent connection for real-time focus block updates.
     * 
     * Events sent:
     * - focus.created: New focus block created
     * - focus.updated: Focus block modified
     * - focus.deleted: Focus block deleted
     * - focus.started: Focus session started
     * - focus.finished: Focus session completed
     * 
     * Authorization: Requires valid JWT bearer token
     * Each user can have max 5 concurrent connections
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream() {
        try {
            UUID userId = authFacade.getCurrentUserId();
            if (userId == null) {
                log.warn("[SSE] Unauthorized SSE connection attempt");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            
            SseEmitter emitter = connectionManager.createEmitter(userId);
            
            if (emitter == null) {
                log.warn("[SSE] User {} exceeded connection limit", userId);
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
            }
            
            // Send initial connection event
            try {
                emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("{\"status\":\"connected\",\"userId\":\"" + userId + "\"}"));
                log.info("[SSE] Successfully established stream for user {}", userId);
            } catch (IOException e) {
                log.error("[SSE] Failed to send initial event to user {}", userId, e);
                emitter.completeWithError(e);
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
            }
            
            return ResponseEntity.ok(emitter);
            
        } catch (Exception e) {
            log.error("[SSE] Error establishing stream", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * Health check endpoint for SSE service.
     */
    @GetMapping("/stream/health")
    public ResponseEntity<SseHealthResponse> health() {
        try {
            UUID userId = authFacade.getCurrentUserId();
            int userConnections = userId != null ? connectionManager.getUserConnectionCount(userId) : 0;
            int totalConnections = connectionManager.getTotalConnections();
            
            return ResponseEntity.ok(new SseHealthResponse(
                "healthy",
                totalConnections,
                userConnections,
                userId
            ));
        } catch (Exception e) {
            log.error("[SSE] Health check failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    public record SseHealthResponse(
        String status,
        int totalConnections,
        int userConnections,
        UUID userId
    ) {}
}
