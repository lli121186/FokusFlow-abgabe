package ch.fokusflow.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoginRateLimiterTest {

    private LoginRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new LoginRateLimiter();
    }

    @Test
    void belowLimit_shouldNotBlock() {
        for (int i = 0; i < LoginRateLimiter.MAX_ATTEMPTS; i++) {
            assertThat(limiter.isBlocked("1.2.3.4")).isFalse();
            limiter.recordAttempt("1.2.3.4");
        }
    }

    @Test
    void afterMaxAttempts_shouldBlock() {
        for (int i = 0; i < LoginRateLimiter.MAX_ATTEMPTS; i++) {
            limiter.recordAttempt("1.2.3.4");
        }
        assertThat(limiter.isBlocked("1.2.3.4")).isTrue();
    }

    @Test
    void differentIps_shouldBeTrackedIndependently() {
        for (int i = 0; i < LoginRateLimiter.MAX_ATTEMPTS; i++) {
            limiter.recordAttempt("10.0.0.1");
        }
        assertThat(limiter.isBlocked("10.0.0.1")).isTrue();
        assertThat(limiter.isBlocked("10.0.0.2")).isFalse();
    }

    @Test
    void freshIp_shouldNeverBeBlocked() {
        assertThat(limiter.isBlocked("192.168.1.99")).isFalse();
    }
}
