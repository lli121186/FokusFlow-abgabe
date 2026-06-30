package ch.fokusflow.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private final JavaMailSender mailSender;
    
    @Value("${fokusflow.mail.from}")
    private String fromAddress;
    
    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }
    
    public void sendSimpleEmail(String to, String subject, String text) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            
            mailSender.send(message);
        } catch (Exception e) {
            System.err.println("[EmailService] Failed to send email: " + e.getMessage());
            throw new RuntimeException("Failed to send email", e);
        }
    }
    
    public void sendTestEmail(String recipient) {
        String subject = "FokusFlow Test E-Mail";
        String text = "Hallo von FokusFlow!\n\n" +
                     "Dies ist eine Test-E-Mail, um die E-Mail-Funktionalität zu überprüfen.\n\n" +
                     "Zeitpunkt: " + java.time.Instant.now() + "\n\n" +
                     "Viele Grüße,\n" +
                     "Dein FokusFlow Team";
        
        sendSimpleEmail(recipient, subject, text);
    }
}
