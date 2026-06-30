package ch.fokusflow.planner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = {"ch.fokusflow.planner", "ch.fokusflow.common.security"})
public class PlannerServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(PlannerServiceApplication.class, args);
  }
}
