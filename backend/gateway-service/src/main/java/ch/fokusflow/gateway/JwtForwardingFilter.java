package ch.fokusflow.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
public class JwtForwardingFilter {
    private static final List<String> PUBLIC_PATH_PREFIXES = List.of(
            "/auth/login",
            "/auth/register",
            "/auth/refresh",
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/refresh",
            "/actuator",
            "/v3/api-docs",
            "/swagger-ui",
            "/swagger-ui.html"
    );

    @Bean
    public GlobalFilter jwtFilter() {
        return (exchange, chain) -> {
            org.springframework.http.server.reactive.ServerHttpRequest req = exchange.getRequest();
            String auth = req.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            org.springframework.http.server.reactive.ServerHttpRequest sanitized = req.mutate()
                    .headers(headers -> {
                        headers.remove("X-User-Id");
                        headers.remove("X-User-Role");
                    })
                    .build();
            if (auth != null && auth.startsWith("Bearer ")) {
                try {
                    SecretKey key = Keys.hmacShaKeyFor(System.getenv()
                            .getOrDefault("JWT_SECRET","dev-secret-change-me-dev-secret-change-me")
                            .getBytes(StandardCharsets.UTF_8));
                    io.jsonwebtoken.Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                            .parseClaimsJws(auth.substring(7)).getBody();
                    org.springframework.http.server.reactive.ServerHttpRequest mutated = sanitized.mutate()
                            .header("X-User-Id", claims.getSubject())
                            .header("X-User-Role", String.valueOf(claims.get("role")))
                            .build();
                    return chain.filter(exchange.mutate().request(mutated).build());
                } catch (Exception ignored) {
                    if (isProtected(req)) {
                        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                        return exchange.getResponse().setComplete();
                    }
                }
            }
            return chain.filter(exchange.mutate().request(sanitized).build());
        };
    }

    private boolean isProtected(org.springframework.http.server.reactive.ServerHttpRequest request) {
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return false;
        }
        String path = request.getURI().getPath();
        return PUBLIC_PATH_PREFIXES.stream().noneMatch(path::startsWith);
    }
}
