package ch.fokusflow.focus;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@ComponentScan(basePackages = {"ch.fokusflow.focus", "ch.fokusflow.common.security"})
public class FocusServiceApplication {
  public static void main(String[] args) { SpringApplication.run(FocusServiceApplication.class, args); }
}
