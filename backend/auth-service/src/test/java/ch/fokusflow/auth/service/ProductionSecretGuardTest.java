package ch.fokusflow.auth.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionSecretGuardTest {

    @Test
    void validate_shouldPassWhenProdSecretIsConfigured() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.profiles.active", "prod")
                .withProperty("JWT_SECRET", "super-long-production-secret-value-123456789");

        ProductionSecretGuard guard = new ProductionSecretGuard(environment);

        assertThatCode(guard::validate).doesNotThrowAnyException();
    }

    @Test
    void validate_shouldFailWhenProdSecretIsMissing() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.profiles.active", "prod");

        ProductionSecretGuard guard = new ProductionSecretGuard(environment);

        assertThatThrownBy(guard::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT_SECRET must be configured in production");
    }

    @Test
    void validate_shouldFailWhenDefaultSecretIsUsed() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("JWT_SECRET", JwtService.DEFAULT_SECRET);

        ProductionSecretGuard guard = new ProductionSecretGuard(environment);

        assertThatThrownBy(guard::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT_SECRET must be configured in production");
    }

    @Test
    void validate_shouldFailWhenNoProfileIsActive() {
        // Guard now runs with @Profile("!dev"), so no active profile = guard is active
        MockEnvironment environment = new MockEnvironment();

        ProductionSecretGuard guard = new ProductionSecretGuard(environment);

        assertThatThrownBy(guard::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT_SECRET must be configured in production");
    }

    @Test
    void validate_shouldPassWhenStrongSecretIsConfiguredOutsideDev() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("JWT_SECRET", "a-very-long-and-random-staging-secret-12345678");

        ProductionSecretGuard guard = new ProductionSecretGuard(environment);

        assertThatCode(guard::validate).doesNotThrowAnyException();
    }
}