package ch.fokusflow.preferences.web;

import ch.fokusflow.preferences.domain.Preferences;
import ch.fokusflow.preferences.repo.PreferencesRepo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PreferencesController.class)
class PreferencesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private PreferencesRepo repo;

    @MockitoBean
    @SuppressWarnings("rawtypes")
    private KafkaTemplate kafkaTemplate;

    private static final String USER_A = "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";
    private static final String USER_B = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb";

    private UUID userAId;
    private Preferences prefsA;

    @BeforeEach
    void setUp() {
        userAId = UUID.fromString(USER_A);

        prefsA = new Preferences();
        prefsA.setUserId(userAId);
        prefsA.setName("Alice");
        prefsA.setEmail("alice@example.com");
        prefsA.setLanguage("de");
        prefsA.setTheme("light");
        prefsA.setNotificationsEnabled(true);
    }

    // ── GET /api/v1/preferences ───────────────────────────────────────────────

    @Test
    void getPreferences_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(get("/api/v1/preferences"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = USER_A)
    void getPreferences_existingUser_returnsStoredPreferences() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));

        mockMvc.perform(get("/api/v1/preferences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"));
    }

    @Test
    @WithMockUser(username = USER_A)
    void getPreferences_noExistingRecord_createsAndReturnsDefaults() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.empty());
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(get("/api/v1/preferences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("de"))
                .andExpect(jsonPath("$.theme").value("light"))
                .andExpect(jsonPath("$.notificationsEnabled").value(true));

        verify(repo).save(any(Preferences.class));
    }

    // ── GET /api/v1/preferences/me ────────────────────────────────────────────

    @Test
    void me_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(get("/api/v1/preferences/me"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = USER_A)
    void me_authenticated_returnsPreferences() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));

        mockMvc.perform(get("/api/v1/preferences/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice"));
    }

    // ── PUT /api/v1/preferences/me ────────────────────────────────────────────

    @Test
    void update_unauthenticated_returns4xx() throws Exception {
        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = USER_A)
    void update_changesNameAndEmail() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> body = new HashMap<>();
        body.put("name", "Alice Updated");
        body.put("email", "alice.updated@example.com");

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value("alice.updated@example.com"));
    }

    // ── Kanalwahl ─────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_A)
    void update_setsNotifyEmail_channelChoice() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> body = Map.of("notifyEmail", "notify@example.com");

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifyEmail").value("notify@example.com"));
    }

    @Test
    @WithMockUser(username = USER_A)
    void update_disablesNotifications() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> body = Map.of("notificationsEnabled", false);

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationsEnabled").value(false));
    }

    // ── Push-Token ────────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_A)
    void update_setsPushToken() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> body = Map.of("pushToken", "fcm-device-token-abc123");

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pushToken").value("fcm-device-token-abc123"));
    }

    // ── Quiet Hours ───────────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_A)
    void update_setsQuietHoursAsJsonString() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> quietHours = Map.of("start", "22:00", "end", "07:00");
        Map<String, Object> body = new HashMap<>();
        body.put("quietHours", quietHours);

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

        verify(repo).save(argThat(p -> p.getQuietHours() != null && !p.getQuietHours().isEmpty()));
    }

    // ── Kafka-Event ───────────────────────────────────────────────────────────

    @Test
    @SuppressWarnings("unchecked")
    @WithMockUser(username = USER_A)
    void update_publishesPreferencesUpdatedKafkaEvent() throws Exception {
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> body = Map.of("theme", "dark");

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

        verify(kafkaTemplate).send(eq("preferences.updated"), any());
    }

    // ── Benutzertrennung ──────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = USER_A)
    void getPreferences_neverQueriesOtherUsersData() throws Exception {
        UUID userBId = UUID.fromString(USER_B);
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));

        mockMvc.perform(get("/api/v1/preferences"))
                .andExpect(status().isOk());

        verify(repo).findById(userAId);
        verify(repo, never()).findById(userBId);
    }

    @Test
    @WithMockUser(username = USER_A)
    void update_savesOnlyAuthenticatedUsersPreferences() throws Exception {
        UUID userBId = UUID.fromString(USER_B);
        when(repo.findById(userAId)).thenReturn(Optional.of(prefsA));
        when(repo.save(any(Preferences.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> body = Map.of("theme", "dark");

        mockMvc.perform(put("/api/v1/preferences/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk());

        // Saved entity always carries User A's ID — never User B's
        verify(repo).save(argThat(p -> userAId.equals(p.getUserId())));
        verify(repo, never()).findById(userBId);
    }
}
