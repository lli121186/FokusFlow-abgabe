package ch.fokusflow.notification.service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FcmService {
    private final FcmTokenStore tokenStore;
    private final boolean enabled;
    private final FirebaseMessaging messaging;
    private final String defaultTitle;

    public FcmService(
        FcmTokenStore tokenStore,
        @Value("${fokusflow.firebase.enabled:false}") boolean enabled,
        @Value("${fokusflow.firebase.credentials:}") String credentialsPath,
        @Value("${fokusflow.firebase.default-title:FokusFlow}") String defaultTitle
    ) {
        this.tokenStore = tokenStore;
        this.enabled = enabled;
        this.defaultTitle = defaultTitle;
        this.messaging = initMessaging(enabled, credentialsPath);
    }

    private FirebaseMessaging initMessaging(boolean enabled, String credentialsPath) {
        if (!enabled) {
            return null;
        }
        try {
            if (!FirebaseApp.getApps().isEmpty()) {
                return FirebaseMessaging.getInstance(FirebaseApp.getApps().get(0));
            }

            GoogleCredentials credentials;
            if (credentialsPath != null && !credentialsPath.isBlank()) {
                try (InputStream in = new FileInputStream(credentialsPath)) {
                    credentials = GoogleCredentials.fromStream(in);
                }
            } else {
                credentials = GoogleCredentials.getApplicationDefault();
            }

            FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(credentials)
                .build();

            FirebaseApp app = FirebaseApp.initializeApp(options);
            return FirebaseMessaging.getInstance(app);
        } catch (Exception ex) {
            System.err.println("[FcmService] Failed to initialize Firebase: " + ex.getMessage());
            return null;
        }
    }

    public void registerToken(UUID userId, String token) {
        if (!enabled || messaging == null) {
            return;
        }
        tokenStore.save(userId, token);
    }

    public void unregisterToken(UUID userId, String token) {
        tokenStore.remove(userId, token);
    }

    public void sendToUser(UUID userId, String title, String body, Map<String, String> data) {
        if (!enabled || messaging == null) {
            return;
        }
        Set<String> tokens = tokenStore.get(userId);
        for (String token : tokens) {
            try {
                Message.Builder builder = Message.builder()
                    .setToken(token)
                    .setNotification(Notification.builder()
                        .setTitle(title != null && !title.isBlank() ? title : defaultTitle)
                        .setBody(body != null ? body : "")
                        .build());
                if (data != null && !data.isEmpty()) {
                    builder.putAllData(data);
                }
                messaging.send(builder.build());
            } catch (Exception ex) {
                System.err.println("[FcmService] Failed to send to token=" + token + " msg=" + ex.getMessage());
            }
        }
    }
}
