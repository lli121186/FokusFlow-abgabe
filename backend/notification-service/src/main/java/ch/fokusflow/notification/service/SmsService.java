package ch.fokusflow.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;
import software.amazon.awssdk.services.sns.model.PublishResponse;

@Service
public class SmsService {
    private final SnsClient snsClient;
    
    @Value("${aws.sns.enabled:false}")
    private boolean snsEnabled;
    
    @Value("${fokusflow.sms.test-number:}")
    private String testPhoneNumber;
    
    public SmsService(
        @Value("${aws.region:eu-central-1}") String awsRegion,
        @Value("${aws.access-key-id:}") String accessKeyId,
        @Value("${aws.secret-access-key:}") String secretAccessKey
    ) {
        if (accessKeyId != null && !accessKeyId.isEmpty() && 
            secretAccessKey != null && !secretAccessKey.isEmpty()) {
            
            AwsBasicCredentials credentials = AwsBasicCredentials.create(accessKeyId, secretAccessKey);
            
            this.snsClient = SnsClient.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .build();
        } else {
            this.snsClient = null;
        }
    }
    
    public void sendSms(String phoneNumber, String message) {
        if (!snsEnabled || snsClient == null) {
            return;
        }
        
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            System.err.println("[SmsService] No phone number provided");
            return;
        }
        
        try {
            // Phone number must be in E.164 format: +41791234567 (CH), +491234567890 (DE)
            if (!phoneNumber.startsWith("+")) {
                System.err.println("[SmsService] Phone number must start with '+' (E.164 format): " + phoneNumber);
                return;
            }
            
            PublishRequest request = PublishRequest.builder()
                .phoneNumber(phoneNumber)
                .message(message)
                .build();
            
            PublishResponse response = snsClient.publish(request);
        } catch (Exception e) {
            System.err.println("[SmsService] Failed to send SMS: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    public void sendTestSms(String phoneNumber) {
        String recipient = (phoneNumber != null && !phoneNumber.isEmpty()) 
            ? phoneNumber 
            : testPhoneNumber;
            
        String message = "FokusFlow Test-SMS\n\n" +
                        "Dies ist eine Test-Nachricht vom FokusFlow Notification Service.\n" +
                        "Falls du diese SMS erhältst, funktioniert das SMS-System korrekt!\n\n" +
                        "Viele Grüße,\n" +
                        "Dein FokusFlow Team";
        
        sendSms(recipient, message);
    }
    
    public void sendFocusStartSms(String phoneNumber, String goal, String startTime, String endTime) {
        String message = String.format(
            "🎯 FokusFlow: Fokusblock gestartet!\n\n" +
            "Ziel: %s\n" +
            "Start: %s\n" +
            "Ende: %s\n\n" +
            "Viel Erfolg!",
            goal, startTime, endTime
        );
        
        sendSms(phoneNumber, message);
    }
    
    public void sendCheckupSms(String phoneNumber, String goal, String checkupTime) {
        String message = String.format(
            "⏰ FokusFlow Checkup\n\n" +
            "Ziel: %s\n" +
            "Zeit: %s\n\n" +
            "Bist du noch auf Kurs?\n" +
            "Weiter so!",
            goal, checkupTime
        );
        
        sendSms(phoneNumber, message);
    }

    public void sendReminderSms(String phoneNumber, String goal) {
        String message = String.format(
            "⏰ FokusFlow Erinnerung\n\n" +
            "Geplanter Fokusblock noch nicht gestartet.\n" +
            "Ziel: %s\n\n" +
            "Bitte starten oder anpassen.",
            goal != null ? goal : "(kein Ziel)"
        );
        sendSms(phoneNumber, message);
    }
    
    public boolean isEnabled() {
        return snsEnabled && snsClient != null;
    }
}
