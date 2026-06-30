package ch.fokusflow.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtForwardingFilterTest {

    private GlobalFilter filter;

    private static final String JWT_SECRET = "dev-secret-change-me-dev-secret-change-me";

    @BeforeEach
    void setUp() {
        filter = new JwtForwardingFilter().jwtFilter();
    }

    @Test
    void validToken_shouldInjectXUserIdAndXUserRoleHeaders() {
        String token = buildToken("user@example.com", "USER");

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/focus-blocks")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> {
            captured.add(ex);
            return Mono.empty();
        }).block();

        assertThat(captured).hasSize(1);
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id"))
                .isEqualTo("user@example.com");
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Role"))
                .isEqualTo("USER");
    }

    @Test
    void noAuthorizationHeader_shouldPassThroughWithoutInjectingHeaders() {
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/focus-blocks")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> {
            captured.add(ex);
            return Mono.empty();
        }).block();

        assertThat(captured).hasSize(1);
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Id")).isNull();
        assertThat(captured.get(0).getRequest().getHeaders().getFirst("X-User-Role")).isNull();
    }

    @Test
    void invalidTokenOnProtectedPath_shouldReturn401() {
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/focus-blocks")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> {
            captured.add(ex);
            return Mono.empty();
        }).block();

        assertThat(captured).isEmpty();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.UNAUTHORIZED);
    }

    @Test
    void tokenSignedWithWrongKeyOnProtectedPath_shouldReturn401() {
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "wrong-secret-key-wrong-secret-key-wrong!!".getBytes(StandardCharsets.UTF_8));
        String fakeToken = Jwts.builder()
                .setSubject("hacker@evil.com")
                .claim("role", "ADMIN")
                .signWith(wrongKey)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/focus-blocks")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + fakeToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> {
            captured.add(ex);
            return Mono.empty();
        }).block();

        assertThat(captured).isEmpty();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(org.springframework.http.HttpStatus.UNAUTHORIZED);
    }

    @Test
    void validToken_shouldAlwaysForwardToChain() {
        String token = buildToken("user@example.com", "USER");

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/plans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        List<ServerWebExchange> captured = new ArrayList<>();
        filter.filter(exchange, ex -> {
            captured.add(ex);
            return Mono.empty();
        }).block();

        // Gateway always forwards — it validates but never blocks
        assertThat(captured).hasSize(1);
    }

    // ── Helper ───────────────────────────────────────────────────────────────

    private String buildToken(String subject, String role) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject(subject)
                .claim("role", role)
                .signWith(key)
                .compact();
    }
}
