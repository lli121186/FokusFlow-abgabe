package ch.fokusflow.common.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthFilterTest {

    private static final String SECRET = "dev-secret-change-me-dev-secret-change-me";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private JwtAuthFilter filter;

    @BeforeEach
    void setUp() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("JWT_SECRET", SECRET);
        filter = new JwtAuthFilter(env);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ── Ablauf: gültiger Token ────────────────────────────────────────────────

    @Test
    void validBearerToken_shouldSetAuthentication() throws Exception {
        String token = buildToken("user-uuid-123", "USER", null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("user-uuid-123");
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void noToken_shouldNotSetAuthentication_andChainContinues() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    // ── Ablauf: abgelaufener Token ────────────────────────────────────────────

    @Test
    void expiredToken_shouldNotSetAuthentication() throws Exception {
        String token = buildToken("user-uuid-123", "USER", new Date(System.currentTimeMillis() - 10_000));

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    // ── Falsche Signatur ──────────────────────────────────────────────────────

    @Test
    void wrongSignatureToken_shouldNotSetAuthentication() throws Exception {
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                "wrong-secret-key-wrong-secret-key-wrong!".getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject("attacker")
                .claim("role", "ADMIN")
                .signWith(wrongKey)
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void malformedToken_shouldNotSetAuthentication_andChainContinues() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    // ── Fehlender Claim ───────────────────────────────────────────────────────

    @Test
    void tokenWithoutSubject_shouldNotSetAuthentication() throws Exception {
        // ST-03: JWT without sub claim must not grant access
        String token = Jwts.builder()
                .claim("role", "USER")
                .signWith(KEY)
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void tokenWithoutRoleClaim_shouldSetAuthenticationWithEmptyAuthorities() throws Exception {
        String token = Jwts.builder()
                .setSubject("user-uuid-123")
                .signWith(KEY)
                .compact();

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("user-uuid-123");
        assertThat(auth.getAuthorities()).isEmpty();
    }

    // ── Rollenabbildung ───────────────────────────────────────────────────────

    @Test
    void tokenWithAdminRole_shouldMapToRoleAdmin() throws Exception {
        String token = buildToken("admin-uuid", "ADMIN", null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @Test
    void tokenWithUserRole_shouldMapToRoleUser() throws Exception {
        String token = buildToken("some-uuid", "USER", null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    // ── Cookie-Token ──────────────────────────────────────────────────────────

    @Test
    void cookieToken_shouldSetAuthentication() throws Exception {
        String token = buildToken("browser-user-uuid", "USER", null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setCookies(new Cookie("access_token", token));

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("browser-user-uuid");
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void bearerTokenTakesPrecedenceOverCookie() throws Exception {
        String bearerToken = buildToken("bearer-user", "USER", null);
        String cookieToken = buildToken("cookie-user", "USER", null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
        req.setCookies(new Cookie("access_token", cookieToken));

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName())
                .isEqualTo("bearer-user");
    }

    @Test
    void cookieWithWrongName_shouldNotSetAuthentication() throws Exception {
        String token = buildToken("some-user", "USER", null);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setCookies(new Cookie("wrong_cookie_name", token));

        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private String buildToken(String subject, String role, Date expiry) {
        var builder = Jwts.builder().setSubject(subject).claim("role", role).signWith(KEY);
        if (expiry != null) builder.setExpiration(expiry);
        return builder.compact();
    }
}
