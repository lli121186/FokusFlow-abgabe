package ch.fokusflow.reflection;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;

@SpringBootApplication
@ComponentScan(basePackages = "ch.fokusflow")
public class ReflectionServiceApplication {
  public static void main(String[] args){ SpringApplication.run(ReflectionServiceApplication.class, args); }
}
