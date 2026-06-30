package ch.fokusflow.reflection.integration;

import ch.fokusflow.reflection.domain.Reflection;
import ch.fokusflow.reflection.events.EventPublisher;
import ch.fokusflow.reflection.repo.ReflectionRepo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReflectionRepoIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("fokusflow_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.flyway.enabled", () -> "false");
    }

    @Autowired
    private ReflectionRepo reflectionRepo;

    @MockitoBean
    @SuppressWarnings("unused")
    private EventPublisher eventPublisher;

    private UUID testUserId;
    private UUID testFocusBlockId;
    private Reflection testReflection;

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testFocusBlockId = UUID.randomUUID();

        testReflection = new Reflection();
        testReflection.setUserId(testUserId);
        testReflection.setFocusBlockId(testFocusBlockId);
        testReflection.setScore(7);
        testReflection.setNote("Productive session");
    }

    @Test
    void shouldSaveAndRetrieveReflection() {
        Reflection saved = reflectionRepo.save(testReflection);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getUserId()).isEqualTo(testUserId);
        assertThat(saved.getFocusBlockId()).isEqualTo(testFocusBlockId);
        assertThat(saved.getScore()).isEqualTo(7);
        assertThat(saved.getNote()).isEqualTo("Productive session");
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void findByUserId_shouldReturnUserReflections() {
        reflectionRepo.save(testReflection);

        Reflection second = new Reflection();
        second.setUserId(testUserId);
        second.setFocusBlockId(UUID.randomUUID());
        second.setScore(9);
        reflectionRepo.save(second);

        List<Reflection> result = reflectionRepo.findByUserId(testUserId);

        assertThat(result).hasSize(2);
        assertThat(result).allMatch(r -> r.getUserId().equals(testUserId));
    }

    @Test
    void findByUserId_shouldReturnEmptyList_whenNoReflections() {
        List<Reflection> result = reflectionRepo.findByUserId(UUID.randomUUID());
        assertThat(result).isEmpty();
    }

    @Test
    void findByUserId_shouldNotReturnOtherUsersReflections() {
        reflectionRepo.save(testReflection);

        Reflection otherUserReflection = new Reflection();
        otherUserReflection.setUserId(UUID.randomUUID());
        otherUserReflection.setFocusBlockId(testFocusBlockId);
        reflectionRepo.save(otherUserReflection);

        List<Reflection> result = reflectionRepo.findByUserId(testUserId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo(testUserId);
    }

    @Test
    void findByFocusBlockId_shouldReturnReflectionsForBlock() {
        reflectionRepo.save(testReflection);

        Reflection anotherForSameBlock = new Reflection();
        anotherForSameBlock.setUserId(UUID.randomUUID());
        anotherForSameBlock.setFocusBlockId(testFocusBlockId);
        reflectionRepo.save(anotherForSameBlock);

        Reflection differentBlock = new Reflection();
        differentBlock.setUserId(testUserId);
        differentBlock.setFocusBlockId(UUID.randomUUID());
        reflectionRepo.save(differentBlock);

        List<Reflection> result = reflectionRepo.findByFocusBlockId(testFocusBlockId);

        assertThat(result).hasSize(2);
        assertThat(result).allMatch(r -> r.getFocusBlockId().equals(testFocusBlockId));
    }

    @Test
    void findByFocusBlockId_shouldReturnEmpty_whenNoReflectionsForBlock() {
        List<Reflection> result = reflectionRepo.findByFocusBlockId(UUID.randomUUID());
        assertThat(result).isEmpty();
    }

    @Test
    void findById_shouldReturnReflection_whenExists() {
        Reflection saved = reflectionRepo.save(testReflection);

        Optional<Reflection> result = reflectionRepo.findById(saved.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(saved.getId());
    }

    @Test
    void findById_shouldReturnEmpty_whenNotExists() {
        Optional<Reflection> result = reflectionRepo.findById(UUID.randomUUID());
        assertThat(result).isEmpty();
    }

    @Test
    void shouldPersistOptionalFields() {
        testReflection.setScore(9);
        testReflection.setNote("Excellent focus session");

        Reflection saved = reflectionRepo.save(testReflection);

        assertThat(saved.getScore()).isEqualTo(9);
        assertThat(saved.getNote()).isEqualTo("Excellent focus session");
    }

    @Test
    void shouldHandleNullOptionalFields() {
        testReflection.setScore(null);
        testReflection.setNote(null);

        Reflection saved = reflectionRepo.save(testReflection);

        assertThat(saved.getScore()).isNull();
        assertThat(saved.getNote()).isNull();
    }

    @Test
    void shouldDeleteReflection() {
        Reflection saved = reflectionRepo.save(testReflection);
        UUID id = saved.getId();

        reflectionRepo.deleteById(id);

        assertThat(reflectionRepo.findById(id)).isEmpty();
    }
}
