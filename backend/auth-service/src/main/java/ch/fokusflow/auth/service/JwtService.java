package ch.fokusflow.auth.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    static final String DEFAULT_SECRET = "dev-secret-change-me-dev-secret-change-me";
    private final SecretKey secretKey;
    private static final int TOKEN_TTL_SECONDS = 3600;

    public JwtService(Environment environment) {
        String secret = environment.getProperty("JWT_SECRET", DEFAULT_SECRET);
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String userId, String email, String role, String sessionId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .setSubject(userId)
                .claim("email", email)
                .claim("role", role)
                .claim("sid", sessionId)
                .setIssuedAt(Date.from(now))
                .setExpiration(Date.from(now.plusSeconds(TOKEN_TTL_SECONDS)))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public int getTokenTtlSeconds() {
        return TOKEN_TTL_SECONDS;
    }
}
