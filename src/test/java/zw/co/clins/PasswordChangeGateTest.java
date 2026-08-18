package zw.co.clins;

import zw.co.clins.entity.Role;
import zw.co.clins.entity.User;
import zw.co.clins.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * An account flagged to change its password must be held to that and nothing
 * else. Without server-side enforcement the flag would be advisory — a client
 * could simply ignore it and use the whole API.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PasswordChangeGateTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String PASSWORD = "temporary-pass-1";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String username;
    private String token;

    @BeforeEach
    void createGatedAccount() throws Exception {
        username = "gated" + (System.nanoTime() % 1_000_000);

        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.test");
        user.setFullName("Gated Person");
        user.setPassword(passwordEncoder.encode(PASSWORD));
        user.setRoles(Set.of(Role.MANAGER));
        user.setMustChangePassword(true);
        userRepository.save(user);

        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn().getResponse().getContentAsString();

        token = MAPPER.readTree(body).get("token").asText();
    }

    @Test
    @DisplayName("ordinary endpoints are refused with a code the client can act on")
    void businessEndpointsAreBlocked() throws Exception {
        mockMvc.perform(get("/api/vehicles").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        mockMvc.perform(get("/api/jobs").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("the caller's own profile stays readable so the UI can render who they are")
    void ownProfileIsStillReadable() throws Exception {
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    @DisplayName("changing the password lifts the gate")
    void changingThePasswordLiftsTheGate() throws Exception {
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"my-own-choice-1\"}"))
                .andExpect(status().isOk());

        assertThat(userRepository.findByUsername(username).orElseThrow().isMustChangePassword()).isFalse();

        // Changing a password revokes every session, so sign in again.
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"my-own-choice-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn().getResponse().getContentAsString();

        String fresh = MAPPER.readTree(body).get("token").asText();
        mockMvc.perform(get("/api/vehicles").header("Authorization", "Bearer " + fresh))
                .andExpect(status().isOk());
    }
}
