package ch.fokusflow.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Security-fokussierte Tests für JwtForwardingFilter:
 * JWT-Manipulation, Header-Injection und 401-Routing-Verhalten.
 */
class JwtForwardingFilterSecurityTest {

    private GlobalFilter filter;
    private static final String JWT_SECRET = "dev-secret-change-me-dev-secret-change-me";

    @BeforeEach
    void setUp() {
        filter = new JwtForwardingFilter().jwtFilter();
    }

    // ── JWT-Manipulation: abgelaufener Token ──────────────────────────────────

    @Test
    void expiredToken_shouldNotInjectHeaders() {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        String expiredToken = Jwts.builder()
                .setSubject("user@example.com")
                .claim("role", "USER")
                .setExpiration(new Date(System.currentTimeMillis() - 10_000))
                .signWith(key)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/plans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        assertThat(captured).isEmpty();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.UNAUTHORIZED);
    }

    // ── JWT-Manipulation: Role-Claim gefälscht ────────────────────────────────

    @Test
    void tokenWithFakeAdminRole_signedWithWrongKey_shouldNotInjectHeaders() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "attacker-key-attacker-key-attacker-key!!".getBytes(StandardCharsets.UTF_8));
        String fakeAdminToken = Jwts.builder()
                .setSubject("attacker@evil.com")
                .claim("role", "ADMIN")
                .signWith(wrongKey)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/admin/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fakeAdminToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        assertThat(captured).isEmpty();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.UNAUTHORIZED);
    }

    // ── Header-Injection: kein JWT, aber X-User-Id direkt gesetzt ────────────

    @Test
    void headerInjectionWithoutJwt_clientXUserIdIsRemoved() {
        // Kein Bearer-Token: der Gateway-Filter ändert die Anfrage NICHT.
        // Downstream-Services, die X-User-Id vertrauen, würden den injizierten Wert sehen.
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/analytics/overview")
                .header("X-User-Id", "injected-attacker-id")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id")).isNull();
    }

    @Test
    void headerInjectionWithValidJwt_injectedHeaderOverwrittenByJwtSubject() {
        String token = buildToken("legitimate-user@example.com", "USER");

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/plans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header("X-User-Id", "injected-attacker-id")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        // JWT-Subject überschreibt den injizierten Header
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id"))
                .isEqualTo("legitimate-user@example.com");
    }

    // ── 401/403-Routing-Verhalten ─────────────────────────────────────────────

    @Test
    void requestWithoutJwt_forwardsWithoutAuthHeaders_downstreamEnforces401() {
        // Gateway self returns never 401 (permitAll) — downstream enforces security
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/reflections")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        assertThat(captured).hasSize(1);
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id")).isNull();
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Role")).isNull();
    }

    @Test
    void invalidTokenOnPublicAuthPath_shouldForwardButStripSpoofedHeaders() {
        MockServerHttpRequest request = MockServerHttpRequest
                .post("/api/v1/auth/login")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt")
                .header("X-User-Id", "spoofed-user")
                .header("X-User-Role", "ADMIN")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        assertThat(captured).hasSize(1);
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id")).isNull();
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Role")).isNull();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void invalidTokenOnOptionsPreflight_shouldForwardButStripSpoofedHeaders() {
        MockServerHttpRequest request = MockServerHttpRequest
                .options("/api/v1/plans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt")
                .header("X-User-Id", "spoofed-user")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

        assertThat(captured).hasSize(1);
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id")).isNull();
        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void validJwt_shouldAlwaysForwardToChainRegardlessOfPath() {
        String token = buildToken("user@example.com", "USER");

        for (String path : List.of("/api/v1/plans", "/api/v1/focus-blocks", "/api/v1/reflections")) {
            MockServerHttpRequest request = MockServerHttpRequest
                    .get(path)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .build();
            MockServerWebExchange exchange = MockServerWebExchange.from(request);

            List<ServerWebExchange> captured = new ArrayList<>();
            filter.filter(exchange, ex -> { captured.add(ex); return Mono.empty(); }).block();

            assertThat(captured).as("should forward for path " + path).hasSize(1);
        }
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private String buildToken(String subject, String role) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder().setSubject(subject).claim("role", role).signWith(key).compact();
    }
}
