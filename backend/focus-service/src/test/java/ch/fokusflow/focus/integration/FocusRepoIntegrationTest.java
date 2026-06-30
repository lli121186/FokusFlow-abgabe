package ch.fokusflow.focus.integration;

import ch.fokusflow.focus.domain.FocusBlock;
import ch.fokusflow.focus.domain.FocusStatus;
import ch.fokusflow.focus.events.EventPublisher;
import ch.fokusflow.focus.repo.FocusRepo;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FocusRepoIntegrationTest {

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
    private FocusRepo focusRepo;

    @MockitoBean
    @SuppressWarnings("unused")
    private EventPublisher eventPublisher;

    private UUID testUserId;
    private FocusBlock testBlock;

    private static final String TEST_WORKSPACE = "default";

    @BeforeEach
    void setUp() {
        testUserId = UUID.randomUUID();
        testBlock = new FocusBlock();
        testBlock.setUserId(testUserId);
        testBlock.setWorkspaceId(TEST_WORKSPACE);
        testBlock.setGoal("Deep Work Session");
        testBlock.setStartAt(OffsetDateTime.now());
        testBlock.setEndAt(OffsetDateTime.now().plusHours(2));
        testBlock.setStatus(FocusStatus.PLANNED);
    }

    @Test
    void shouldSaveAndRetrieveFocusBlock() {
        // When
        FocusBlock savedBlock = focusRepo.save(testBlock);

        // Then
        assertThat(savedBlock.getId()).isNotNull();
        assertThat(savedBlock.getUserId()).isEqualTo(testUserId);
        assertThat(savedBlock.getGoal()).isEqualTo("Deep Work Session");
        assertThat(savedBlock.getStatus()).isEqualTo(FocusStatus.PLANNED);
        assertThat(savedBlock.getStartAt()).isNotNull();
        assertThat(savedBlock.getEndAt()).isNotNull();
    }

    @Test
    void findByUserId_shouldReturnUserBlocks() {
        // Given
        focusRepo.save(testBlock);
        
        FocusBlock anotherBlock = new FocusBlock();
        anotherBlock.setUserId(testUserId);
        anotherBlock.setWorkspaceId(TEST_WORKSPACE);
        anotherBlock.setGoal("Study Time");
        anotherBlock.setStartAt(OffsetDateTime.now().plusHours(3));
        anotherBlock.setEndAt(OffsetDateTime.now().plusHours(4));
        anotherBlock.setStatus(FocusStatus.PLANNED);
        focusRepo.save(anotherBlock);

        // When
        List<FocusBlock> userBlocks = focusRepo.findByUserIdAndWorkspaceId(testUserId, TEST_WORKSPACE);

        // Then
        assertThat(userBlocks).hasSize(2);
        assertThat(userBlocks).allMatch(block -> block.getUserId().equals(testUserId));
    }

    @Test
    void findByUserId_shouldReturnEmptyList_whenNoBlocksExist() {
        // Given
        UUID nonExistentUserId = UUID.randomUUID();

        // When
        List<FocusBlock> userBlocks = focusRepo.findByUserIdAndWorkspaceId(nonExistentUserId, TEST_WORKSPACE);

        // Then
        assertThat(userBlocks).isEmpty();
    }

    @Test
    void findByUserId_shouldNotReturnOtherUsersBlocks() {
        // Given
        focusRepo.save(testBlock);
        
        UUID otherUserId = UUID.randomUUID();
        FocusBlock otherUserBlock = new FocusBlock();
        otherUserBlock.setUserId(otherUserId);
        otherUserBlock.setWorkspaceId(TEST_WORKSPACE);
        otherUserBlock.setGoal("Other User's Work");
        otherUserBlock.setStartAt(OffsetDateTime.now());
        otherUserBlock.setEndAt(OffsetDateTime.now().plusHours(1));
        otherUserBlock.setStatus(FocusStatus.PLANNED);
        focusRepo.save(otherUserBlock);

        // When
        List<FocusBlock> userBlocks = focusRepo.findByUserIdAndWorkspaceId(testUserId, TEST_WORKSPACE);

        // Then
        assertThat(userBlocks).hasSize(1);
        assertThat(userBlocks.get(0).getUserId()).isEqualTo(testUserId);
    }

    @Test
    void findById_shouldReturnBlock_whenExists() {
        // Given
        FocusBlock savedBlock = focusRepo.save(testBlock);
        UUID blockId = savedBlock.getId();

        // When
        Optional<FocusBlock> result = focusRepo.findById(blockId);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(blockId);
    }

    @Test
    void findById_shouldReturnEmpty_whenNotExists() {
        // Given
        UUID randomId = UUID.randomUUID();

        // When
        Optional<FocusBlock> result = focusRepo.findById(randomId);

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldUpdateFocusBlock() {
        // Given
        FocusBlock savedBlock = focusRepo.save(testBlock);
        UUID blockId = savedBlock.getId();

        // When
        savedBlock.setStatus(FocusStatus.STARTED);
        savedBlock.setGoal("Updated Goal");
        focusRepo.save(savedBlock);

        // Then
        Optional<FocusBlock> updatedBlock = focusRepo.findById(blockId);
        assertThat(updatedBlock).isPresent();
        assertThat(updatedBlock.get().getStatus()).isEqualTo(FocusStatus.STARTED);
        assertThat(updatedBlock.get().getGoal()).isEqualTo("Updated Goal");
    }

    @Test
    void shouldDeleteFocusBlock() {
        // Given
        FocusBlock savedBlock = focusRepo.save(testBlock);
        UUID blockId = savedBlock.getId();

        // When
        focusRepo.deleteById(blockId);

        // Then
        Optional<FocusBlock> result = focusRepo.findById(blockId);
        assertThat(result).isEmpty();
    }

    @Test
    void shouldPersistOptionalFields() {
        // Given
        testBlock.setColor("#FF5733");
        testBlock.setDescription("Important meeting preparation");
        testBlock.setCheckupAt(OffsetDateTime.now().plusHours(1));

        // When
        FocusBlock savedBlock = focusRepo.save(testBlock);

        // Then
        assertThat(savedBlock.getColor()).isEqualTo("#FF5733");
        assertThat(savedBlock.getDescription()).isEqualTo("Important meeting preparation");
        assertThat(savedBlock.getCheckupAt()).isNotNull();
    }

    @Test
    void shouldHandleNullOptionalFields() {
        // Given
        testBlock.setColor(null);
        testBlock.setDescription(null);
        testBlock.setCheckupAt(null);

        // When
        FocusBlock savedBlock = focusRepo.save(testBlock);

        // Then
        assertThat(savedBlock.getColor()).isNull();
        assertThat(savedBlock.getDescription()).isNull();
        assertThat(savedBlock.getCheckupAt()).isNull();
    }

    @Test
    void shouldMaintainTemporalOrdering() {
        // Given
        OffsetDateTime now = OffsetDateTime.now();
        
        FocusBlock block1 = new FocusBlock();
        block1.setUserId(testUserId);
        block1.setWorkspaceId(TEST_WORKSPACE);
        block1.setGoal("Morning Work");
        block1.setStartAt(now);
        block1.setEndAt(now.plusHours(2));
        block1.setStatus(FocusStatus.PLANNED);
        
        FocusBlock block2 = new FocusBlock();
        block2.setUserId(testUserId);
        block2.setWorkspaceId(TEST_WORKSPACE);
        block2.setGoal("Afternoon Work");
        block2.setStartAt(now.plusHours(3));
        block2.setEndAt(now.plusHours(5));
        block2.setStatus(FocusStatus.PLANNED);

        // When
        focusRepo.save(block1);
        focusRepo.save(block2);

        // Then
        List<FocusBlock> blocks = focusRepo.findByUserIdAndWorkspaceId(testUserId, TEST_WORKSPACE);
        assertThat(blocks).hasSize(2);
        
        // Verify temporal ordering is preserved
        FocusBlock firstBlock = blocks.stream()
                .filter(b -> b.getGoal().equals("Morning Work"))
                .findFirst()
                .orElseThrow();
        FocusBlock secondBlock = blocks.stream()
                .filter(b -> b.getGoal().equals("Afternoon Work"))
                .findFirst()
                .orElseThrow();
                
        assertThat(firstBlock.getStartAt()).isBefore(secondBlock.getStartAt());
    }

    @Test
    void shouldHandleMultipleStatuses() {
        // Given
        FocusBlock plannedBlock = createBlock("PLANNED");
        FocusBlock startedBlock = createBlock("STARTED");
        FocusBlock finishedBlock = createBlock("FINISHED");

        // When
        focusRepo.save(plannedBlock);
        focusRepo.save(startedBlock);
        focusRepo.save(finishedBlock);

        // Then
        List<FocusBlock> allBlocks = focusRepo.findByUserIdAndWorkspaceId(testUserId, TEST_WORKSPACE);
        assertThat(allBlocks).hasSize(3);
        assertThat(allBlocks).extracting(FocusBlock::getStatus)
                .containsExactlyInAnyOrder(FocusStatus.PLANNED, FocusStatus.STARTED, FocusStatus.FINISHED);
    }

    private FocusBlock createBlock(String status) {
        FocusBlock block = new FocusBlock();
        block.setUserId(testUserId);
        block.setWorkspaceId(TEST_WORKSPACE);
        block.setGoal("Test Goal - " + status);
        block.setStartAt(OffsetDateTime.now());
        block.setEndAt(OffsetDateTime.now().plusHours(1));
        block.setStatus(FocusStatus.valueOf(status));
        return block;
    }
}
