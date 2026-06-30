package ch.fokusflow.auth.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void encode_shouldProduceBcryptHash() {
        String raw = "MySecurePassword123";
        String hashed = encoder.encode(raw);

        assertThat(hashed).startsWith("$2a$");
        assertThat(hashed).isNotEqualTo(raw);
    }

    @Test
    void matches_shouldReturnTrue_forCorrectPassword() {
        String raw = "MySecurePassword123";
        String hashed = encoder.encode(raw);

        assertThat(encoder.matches(raw, hashed)).isTrue();
    }

    @Test
    void matches_shouldReturnFalse_forWrongPassword() {
        String hashed = encoder.encode("CorrectPassword");

        assertThat(encoder.matches("WrongPassword", hashed)).isFalse();
    }

    @Test
    void encode_shouldProduceDifferentHashesForSamePassword() {
        String raw = "SamePassword";
        String hash1 = encoder.encode(raw);
        String hash2 = encoder.encode(raw);

        assertThat(hash1).isNotEqualTo(hash2);
        assertThat(encoder.matches(raw, hash1)).isTrue();
        assertThat(encoder.matches(raw, hash2)).isTrue();
    }

    @Test
    void encode_shouldNotContainRawPassword() {
        String raw = "PlainTextPassword";
        String hashed = encoder.encode(raw);

        assertThat(hashed).doesNotContain(raw);
    }
}
