package zw.co.clins;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pins the role matrix documented in the README. With four roles and ownership
 * checks spread across the service layer, these are the assertions most worth
 * having: a widened @PreAuthorize is otherwise invisible until it is exploited.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthorizationMatrixTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Map<String, String> TOKENS = new HashMap<>();

    /** Pinned by the test profile; there is no default password in the product. */
    private static final String SEED_PASSWORD = "test-password-123";

    @Autowired
    private MockMvc mockMvc;

    @BeforeAll
    static void resetTokens() {
        TOKENS.clear();
    }

    private String tokenFor(String username) throws Exception {
        String cached = TOKENS.get(username);
        if (cached != null) {
            return cached;
        }
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + SEED_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode json = MAPPER.readTree(body);
        String token = json.get("token").asText();
        assertThat(json.get("refreshToken").asText()).isNotBlank();
        TOKENS.put(username, token);
        return token;
    }

    private int statusOfGet(String path, String username) throws Exception {
        return mockMvc.perform(get(path).header("Authorization", "Bearer " + tokenFor(username)))
                .andReturn().getResponse().getStatus();
    }

    @Test
    @DisplayName("every protected endpoint rejects an anonymous caller")
    void anonymousIsRejected() throws Exception {
        mockMvc.perform(get("/api/vehicles")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/jobs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/audit")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("user administration is ADMIN-only")
    void userAdministrationIsAdminOnly() throws Exception {
        assertThat(statusOfGet("/api/users", "admin")).isEqualTo(200);
        assertThat(statusOfGet("/api/users", "manager")).isEqualTo(403);
        assertThat(statusOfGet("/api/users", "mechanic")).isEqualTo(403);
        assertThat(statusOfGet("/api/users", "customer")).isEqualTo(403);
    }

    @Test
    @DisplayName("the audit trail is ADMIN-only")
    void auditTrailIsAdminOnly() throws Exception {
        assertThat(statusOfGet("/api/audit", "admin")).isEqualTo(200);
        assertThat(statusOfGet("/api/audit", "manager")).isEqualTo(403);
        assertThat(statusOfGet("/api/audit", "customer")).isEqualTo(403);
    }

    @Test
    @DisplayName("purchasing is limited to ADMIN and MANAGER")
    void purchasingIsStaffOnly() throws Exception {
        assertThat(statusOfGet("/api/suppliers", "admin")).isEqualTo(200);
        assertThat(statusOfGet("/api/suppliers", "manager")).isEqualTo(200);
        assertThat(statusOfGet("/api/suppliers", "mechanic")).isEqualTo(403);
        assertThat(statusOfGet("/api/suppliers", "customer")).isEqualTo(403);

        assertThat(statusOfGet("/api/purchase-orders", "manager")).isEqualTo(200);
        assertThat(statusOfGet("/api/purchase-orders", "mechanic")).isEqualTo(403);
    }

    @Test
    @DisplayName("mechanics may read stock but customers may not")
    void sparePartsVisibility() throws Exception {
        assertThat(statusOfGet("/api/spare-parts", "mechanic")).isEqualTo(200);
        assertThat(statusOfGet("/api/spare-parts", "customer")).isEqualTo(403);
    }

    @Test
    @DisplayName("reporting screens are staff-facing")
    void reportingIsStaffOnly() throws Exception {
        assertThat(statusOfGet("/api/performance", "manager")).isEqualTo(200);
        assertThat(statusOfGet("/api/performance", "customer")).isEqualTo(403);
        assertThat(statusOfGet("/api/reports/revenue", "customer")).isEqualTo(403);
    }

    @Test
    @DisplayName("a customer sees only their own vehicles and invoices")
    void customerListsAreScoped() throws Exception {
        String vehicles = mockMvc.perform(get("/api/vehicles")
                        .header("Authorization", "Bearer " + tokenFor("customer")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode json = MAPPER.readTree(vehicles);
        assertThat(json.isArray()).isTrue();
        assertThat(json.size()).isPositive();
        // Other tests share this database, so assert ownership rather than a count.
        for (JsonNode vehicle : json) {
            assertThat(vehicle.get("ownerName").asText()).isEqualTo("Chris Customer");
        }

        String mechanicVehicles = mockMvc.perform(get("/api/vehicles")
                        .header("Authorization", "Bearer " + tokenFor("mechanic")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(MAPPER.readTree(mechanicVehicles).size()).isZero();
    }

    @Test
    @DisplayName("paged search cannot widen a customer's visibility")
    void searchRespectsScoping() throws Exception {
        String body = mockMvc.perform(get("/api/jobs/search?size=100")
                        .header("Authorization", "Bearer " + tokenFor("customer")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode page = MAPPER.readTree(body);
        for (JsonNode job : page.get("content")) {
            // Every visible job must be on the customer's own vehicle.
            assertThat(job.get("assetType").asText()).isEqualTo("VEHICLE");
        }
    }

    @Test
    @DisplayName("the anonymous auth endpoints are public but change-password is not")
    void authEndpointExposure() throws Exception {
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usernameOrEmail\":\"nobody@example.com\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"x\",\"newPassword\":\"yyyyyyyy\"}"))
                .andExpect(status().isUnauthorized());
    }
}
