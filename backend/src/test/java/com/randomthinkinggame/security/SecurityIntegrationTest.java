package com.randomthinkinggame.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.randomthinkinggame.dto.LoginRequest;
import com.randomthinkinggame.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Test
    void registrationAssignsPlayerRoleAndReturnsJwt() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("sec_" + suffix);
        req.setEmail("admin@randomthinkinggame.com".equals("sec_" + suffix) ? "x" : "sec_" + suffix + "@test.com");
        req.setPassword("StrongPass123!");
        req.setConfirmPassword("StrongPass123!");

        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).get("data");
        assertEquals("PLAYER", data.get("role").asText());
        String token = data.get("token").asText();
        assertNotNull(token);
        assertEquals("PLAYER", jwtService.extractRole(token));
    }

    @Test
    void unauthenticatedRequestsToProtectedEndpointsReturn401() throws Exception {
        mockMvc.perform(get("/api/duel/open")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payments/entitlement")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/coin-wallet/balance")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/wallet/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/players/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/multiplayer/rooms")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/unknown-protected-endpoint")).andExpect(status().isUnauthorized());
    }

    @Test
    void playerCannotAccessAnotherPlayersLegacyWalletOrUnauthorizedRefund() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("wsec_" + suffix);
        req.setEmail("wsec_" + suffix + "@test.com");
        req.setPassword("StrongPass123!");
        req.setConfirmPassword("StrongPass123!");

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("data");
        String token = data.get("token").asText();
        long otherId = data.get("id").asLong() + 999;

        mockMvc.perform(get("/api/wallet/" + otherId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/players/" + otherId).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/wallet/" + otherId + "/daily-login").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/wallet/" + otherId + "/daily-challenge").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/wallet/" + otherId + "/purchase")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":\"theme_neon\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/coin-wallet/refund")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":" + otherId + ",\"matchReference\":\"M1\"}"))
                .andExpect(status().isForbidden());

        // Public guest login and leaderboard remain accessible
        mockMvc.perform(post("/api/auth/guest?nickname=PublicGuest")).andExpect(status().isOk());
        mockMvc.perform(get("/api/leaderboard")).andExpect(status().isOk());
    }

    @Test
    void webhookAccessibleWithoutJwtButRejectsInvalidSignature() throws Exception {
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "invalid_sig")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"payment.captured\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidJwtTokenIsRejectedWith401() throws Exception {
        mockMvc.perform(get("/api/duel/open")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void playerCannotAccessAdminOrOtherPlayersPaymentHistory() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("p_" + suffix);
        req.setEmail("p_" + suffix + "@test.com");
        req.setPassword("StrongPass123!");
        req.setConfirmPassword("StrongPass123!");

        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("data");
        String token = data.get("token").asText();
        long playerId = data.get("id").asLong();

        mockMvc.perform(get("/api/admin/stats")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/payments/history/" + (playerId + 999))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginRejectsInvalidPassword() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("l_" + suffix);
        req.setEmail("l_" + suffix + "@test.com");
        req.setPassword("StrongPass123!");
        req.setConfirmPassword("StrongPass123!");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk());

        LoginRequest badLogin = new LoginRequest();
        badLogin.setEmail("l_" + suffix + "@test.com");
        badLogin.setPassword("WrongPassword!");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badLogin)))
                .andExpect(status().isBadRequest());
    }
}
