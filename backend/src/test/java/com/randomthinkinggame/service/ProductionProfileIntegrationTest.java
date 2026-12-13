package com.randomthinkinggame.service;

import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.repository.CoinPackageRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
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

    @Test
    void prodProfileStartsWithoutDataInitializerOrDemoAccounts() {
        assertFalse(applicationContext.containsBean("dataInitializer"),
                "DataInitializer must not be loaded under prod profile");
        assertEquals(0L, playerRepository.count(),
                "No default admin, guest, or sample accounts should be created in prod");
        assertTrue(coinPackageRepository.count() > 0,
                "Default coin packages should still be initialized");
        var p = playerRepository.save(new com.randomthinkinggame.entity.Player("prod_test", "prod_test@example.com", "pass", "PLAYER"));
        assertThrows(BadRequestException.class,
                () -> razorpayPaymentService.createOrder(p.getId(), "PREMIUM_ARENA_PASS"),
                "Payment order creation should fail gracefully when Razorpay is not configured");
    }
}
