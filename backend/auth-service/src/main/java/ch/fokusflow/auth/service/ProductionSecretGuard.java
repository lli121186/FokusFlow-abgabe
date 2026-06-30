package ch.fokusflow.auth.service;

import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
@Profile("!dev")
public class ProductionSecretGuard {

    private final Environment environment;

    public ProductionSecretGuard(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        String secret = environment.getProperty("JWT_SECRET");
        if (secret == null || secret.isBlank() || JwtService.DEFAULT_SECRET.equals(secret)) {
            throw new IllegalStateException("JWT_SECRET must be configured in production");
        }
    }
}