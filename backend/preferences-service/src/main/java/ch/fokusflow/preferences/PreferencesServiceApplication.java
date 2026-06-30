package ch.fokusflow.preferences;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"ch.fokusflow.preferences", "ch.fokusflow.common.security"})
public class PreferencesServiceApplication {
  public static void main(String[] args){ SpringApplication.run(PreferencesServiceApplication.class, args); }
}
