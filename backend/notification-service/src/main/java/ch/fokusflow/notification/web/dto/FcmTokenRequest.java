package ch.fokusflow.notification.web.dto;

import java.util.UUID;

public record FcmTokenRequest(UUID userId, String token, String fcmToken) {
    public FcmTokenRequest(UUID userId, String token) {
        this(userId, token, null);
    }

    public String resolvedToken() {
        return token != null && !token.isBlank() ? token : fcmToken;
    }
}
