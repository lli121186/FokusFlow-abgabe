package ch.fokusflow.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"ch.fokusflow.notification", "ch.fokusflow.common.security"})
@EnableScheduling
public class NotificationServiceApplication {
  public static void main(String[] args) { SpringApplication.run(NotificationServiceApplication.class, args); }
}
