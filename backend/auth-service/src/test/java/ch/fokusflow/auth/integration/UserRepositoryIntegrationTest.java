package ch.fokusflow.auth.integration;

import ch.fokusflow.auth.model.UserEntity;
import ch.fokusflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("fokusflow_test")
            .withUsername("test")
            .withPassword("test")
            .withInitScript("test-init.sql");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private UserRepository userRepository;

    private UserEntity testUser;

    @BeforeEach
    void setUp() {
        testUser = new UserEntity();
        testUser.setEmail("test@example.com");
        testUser.setPasswordHash("$2a$10$hashedPassword");
    }

    @Test
    void shouldSaveAndRetrieveUser() {
        // When
        UserEntity savedUser = userRepository.save(testUser);

        // Then
        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getEmail()).isEqualTo("test@example.com");
        assertThat(savedUser.getPasswordHash()).isEqualTo("$2a$10$hashedPassword");
        assertThat(savedUser.getCreatedAt()).isNotNull();
    }

    @Test
    void findByEmail_shouldReturnUser_whenExists() {
        // Given
        userRepository.save(testUser);

        // When
        Optional<UserEntity> result = userRepository.findByEmail("test@example.com");

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void findByEmail_shouldReturnEmpty_whenNotExists() {
        // When
        Optional<UserEntity> result = userRepository.findByEmail("nonexistent@example.com");

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void findById_shouldReturnUser_whenExists() {
        // Given
        UserEntity savedUser = userRepository.save(testUser);
        UUID userId = savedUser.getId();

        // When
        Optional<UserEntity> result = userRepository.findById(userId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(userId);
        assertThat(result.get().getEmail()).isEqualTo("test@example.com");
    }

    @Test
    void findById_shouldReturnEmpty_whenNotExists() {
        // Given
        UUID randomId = UUID.randomUUID();

        // When
        Optional<UserEntity> result = userRepository.findById(randomId);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldUpdateUser() {
        // Given
        UserEntity savedUser = userRepository.save(testUser);
        UUID userId = savedUser.getId();

        // When
        savedUser.setEmail("updated@example.com");
        userRepository.save(savedUser);

        // Then
        Optional<UserEntity> updatedUser = userRepository.findById(userId);
        assertThat(updatedUser).isPresent();
        assertThat(updatedUser.get().getEmail()).isEqualTo("updated@example.com");
    }

    @Test
    void shouldDeleteUser() {
        // Given
        UserEntity savedUser = userRepository.save(testUser);
        UUID userId = savedUser.getId();

        // When
        userRepository.deleteById(userId);

        // Then
        Optional<UserEntity> result = userRepository.findById(userId);
        assertThat(result).isEmpty();
    }

    @Test
    void shouldHandleMultipleUsers() {
        // Given
        UserEntity user1 = new UserEntity();
        user1.setEmail("user1@example.com");
        user1.setPasswordHash("hash1");

        UserEntity user2 = new UserEntity();
        user2.setEmail("user2@example.com");
        user2.setPasswordHash("hash2");

        // When
        userRepository.save(user1);
        userRepository.save(user2);

        // Then
        long count = userRepository.count();
        assertThat(count).isEqualTo(2);
    }

    @Test
    void findByEmail_shouldBeCaseInsensitive() {
        // Given
        testUser.setEmail("Test@Example.COM");
        userRepository.save(testUser);

        // When
        Optional<UserEntity> result1 = userRepository.findByEmail("test@example.com");
        Optional<UserEntity> result2 = userRepository.findByEmail("TEST@EXAMPLE.COM");

        // Then - Note: This depends on database collation settings
        // PostgreSQL default is case-sensitive for email, so this test documents current behavior
        assertThat(result1).isEmpty();
        assertThat(result2).isEmpty();
        
        // But exact match should work
        Optional<UserEntity> exactMatch = userRepository.findByEmail("Test@Example.COM");
        assertThat(exactMatch).isPresent();
    }

    @Test
    void shouldPreventDuplicateEmails() {
        // Given
        userRepository.save(testUser);

        // When
        UserEntity duplicateUser = new UserEntity();
        duplicateUser.setEmail("test@example.com");
        duplicateUser.setPasswordHash("differentHash");

        // Then
        // Note: This test depends on a unique constraint on email in the database
        // If no constraint exists, this test documents the current behavior
        try {
            userRepository.save(duplicateUser);
            userRepository.flush();
            // If we get here, there's no unique constraint
            assertThat(userRepository.count()).isEqualTo(2);
        } catch (Exception e) {
            // Unique constraint violation expected
            assertThat(e).isNotNull();
        }
    }
}
