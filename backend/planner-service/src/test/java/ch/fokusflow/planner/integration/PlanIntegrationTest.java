package ch.fokusflow.planner.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * Testcontainers-based integration tests for the planner service.
 *
 * Uses the "dev" profile so that DevWebSecurityConfig (permit-all, no JWT filter)
 * is active. @WithMockUser / SecurityMockMvcRequestPostProcessors.user() then
 * control which principal the controller sees.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("dev")
class PlanIntegrationTest {

    static final String USER_A = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    static final String USER_B = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15")
            .withDatabaseName("fokusflow")
            .withUsername("fokusflow")
            .withPassword("f3r13n")
            .withInitScript("db/init-test.sql");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.flyway.enabled", () -> "false");
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = USER_A)
    void createAndRetrievePlan() throws Exception {
        String planBody = "{\"weekStart\":\"2026-06-30\",\"title\":\"Week 27\"}";

        var createResult = mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(planBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("Week 27"))
                .andReturn();

        String response = createResult.getResponse().getContentAsString();
        String planId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(response).get("id").asText();

        // Retrieve plans for USER_A and confirm the newly created plan appears
        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + planId + "')]").exists());
    }

    @Test
    @WithMockUser(username = USER_A)
    void planIsNotVisibleToOtherUser() throws Exception {
        // Create a plan as USER_A
        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"weekStart\":\"2026-07-07\",\"title\":\"Private Plan\"}"))
                .andExpect(status().isCreated());

        // USER_B should not see USER_A's plans
        mockMvc.perform(get("/api/v1/plans")
                        .with(user(USER_B)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.title == 'Private Plan')]").doesNotExist());
    }

    @Test
    @WithMockUser(username = USER_A)
    void createPlan_defaultsToPersonalWorkspace() throws Exception {
        var createResult = mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"weekStart\":\"2026-07-14\",\"title\":\"Default WS\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workspaceId").value("personal"))
                .andReturn();

        String planId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(createResult.getResponse().getContentAsString()).get("id").asText();

        // Explicit workspace header "personal" retrieves the same plan
        mockMvc.perform(get("/api/v1/plans")
                        .header("X-Workspace-Id", "personal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + planId + "')]").exists());
    }

    @Test
    @WithMockUser(username = USER_A)
    void createPlan_withCustomWorkspace_notInDefaultWorkspace() throws Exception {
        mockMvc.perform(post("/api/v1/plans")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Workspace-Id", "team-alpha")
                        .content("{\"weekStart\":\"2026-07-21\",\"title\":\"Team Plan\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.workspaceId").value("team-alpha"));

        // "personal" workspace should not contain the team plan
        mockMvc.perform(get("/api/v1/plans")
                        .header("X-Workspace-Id", "personal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.title == 'Team Plan')]").doesNotExist());
    }
}
