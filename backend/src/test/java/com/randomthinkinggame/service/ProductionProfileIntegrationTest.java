package com.randomthinkinggame.service;

import com.randomthinkinggame.exception.ServiceUnavailableException;
import com.randomthinkinggame.repository.CoinPackageRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Testcontainers
class ProductionProfileIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.40")
            .withDatabaseName("rtg_prod_profile_test")
            .withUsername("testuser")
            .withPassword("testpass");

    @DynamicPropertySource
    static void overrideProps(DynamicPropertyRegistry registry) {
        registry.add("DB_URL", mysql::getJdbcUrl);
        registry.add("DB_USERNAME", mysql::getUsername);
        registry.add("DB_PASSWORD", mysql::getPassword);
        registry.add("JWT_SECRET", () -> "prod_profile_test_jwt_secret_key_with_sufficient_length_256_bits");
        registry.add("CORS_ALLOWED_ORIGINS", () -> "https://random-thinking-game.onrender.com");
    }

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private CoinPackageRepository coinPackageRepository;

    @Autowired
    private RazorpayPaymentService razorpayPaymentService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Test
    void prodProfileStartsWithoutDataInitializerOrDemoAccounts() throws Exception {
        assertFalse(applicationContext.containsBean("dataInitializer"),
                "DataInitializer must not be loaded under prod profile");
        assertEquals(0L, playerRepository.count(),
                "No default admin, guest, or sample accounts should be created in prod");
        assertTrue(coinPackageRepository.count() > 0,
                "Default coin packages should still be initialized");
        var p = playerRepository.save(new com.randomthinkinggame.entity.Player("prod_test", "prod_test@example.com", "pass", "PLAYER"));
        assertThrows(ServiceUnavailableException.class,
                () -> razorpayPaymentService.createOrder(p.getId(), "MONTHLY"),
                "Payment order creation should fail gracefully when Razorpay is not configured");

        String token = jwtService.generateToken(p.getId(), p.getEmail(), p.getRole());

        mockMvc.perform(get("/api/coin-wallet/packages"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/coin-wallet/create-order")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packageCode\":\"PACK_500\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Payment services are currently unavailable."));

        mockMvc.perform(post("/api/coin-wallet/verify-payment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayOrderId\":\"ord_1\",\"razorpayPaymentId\":\"pay_1\",\"razorpaySignature\":\"sig_1\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Payment services are currently unavailable."));

        mockMvc.perform(post("/api/payments/create-order")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planCode\":\"MONTHLY\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Payment services are currently unavailable."));

        mockMvc.perform(post("/api/payments/verify")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayOrderId\":\"ord_1\",\"razorpayPaymentId\":\"pay_1\",\"razorpaySignature\":\"sig_1\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Payment services are currently unavailable."));

        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", "sig_1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event\":\"payment.captured\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Payment services are currently unavailable."));
    }
}
