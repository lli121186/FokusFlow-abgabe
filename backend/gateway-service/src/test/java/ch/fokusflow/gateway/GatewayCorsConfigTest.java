package ch.fokusflow.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayCorsConfigTest {

    private CorsConfiguration corsConfig;

    @BeforeEach
    void setUp() {
        corsConfig = buildCorsConfig("http://localhost:4200,https://app.example.com");
    }

    private CorsConfiguration buildCorsConfig(String origins) {
        return new CorsConfig().buildCorsConfiguration(origins);
    }

    // ── Erlaubte Origin ───────────────────────────────────────────────────────

    @Test
    void preflightFromAllowedOrigin_shouldSetAllowOriginHeader() {
        assertThat(corsConfig.checkOrigin("http://localhost:4200")).isEqualTo("http://localhost:4200");
    }

    @Test
    void preflightFromSecondAllowedOrigin_shouldSetAllowOriginHeader() {
        assertThat(corsConfig.checkOrigin("https://app.example.com")).isEqualTo("https://app.example.com");
    }

    @Test
    void wildcardOriginPattern_shouldAllowMatchingOrigin() {
        CorsConfiguration wildcardConfig = buildCorsConfig("https://*.preview.example.com");
        assertThat(wildcardConfig.checkOrigin("https://branch.preview.example.com"))
                .isEqualTo("https://branch.preview.example.com");
    }

    // ── Nicht erlaubte Origin ─────────────────────────────────────────────────

    @Test
    void preflightFromDisallowedOrigin_shouldNotSetAllowOriginHeader() {
        assertThat(corsConfig.checkOrigin("https://evil.com")).isNull();
    }

    @Test
    void preflightFromNoOrigin_shouldNotSetAllowOriginHeader() {
        assertThat(corsConfig.checkOrigin(null)).isNull();
    }

    // ── Allowed-Methods ───────────────────────────────────────────────────────

    @Test
    void preflight_shouldAllowConfiguredMethods() {
        assertThat(corsConfig.getAllowedMethods()).contains("DELETE");
    }

    // ── Credentials ───────────────────────────────────────────────────────────

    @Test
    void preflight_shouldAllowCredentials() {
        assertThat(corsConfig.getAllowCredentials()).isTrue();
    }
}
