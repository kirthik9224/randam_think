package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.PaymentTransaction;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.entity.PremiumEntitlement;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.repository.PaymentTransactionRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumEntitlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = {
    "razorpay.key.id=",
    "razorpay.key.secret=test_secret_xyz",
    "razorpay.webhook.secret=whsec_test_123"
})
class RazorpayPaymentServiceTest {

    @Autowired
    private RazorpayPaymentService paymentService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private PaymentTransactionRepository paymentRepository;

    @Autowired
    private PremiumEntitlementRepository entitlementRepository;

    private Player user;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        user = playerRepository.save(new Player("pay_u_" + suffix, "pay_" + suffix + "@test.com", "pass", "PLAYER"));
    }

    private PaymentTransaction seedPendingTx(String orderId, String planCode, long amount) {
        PaymentTransaction tx = new PaymentTransaction();
        tx.setPlayer(user);
        tx.setPlanCode(planCode);
        tx.setRazorpayOrderId(orderId);
        tx.setAmountInPaise(amount);
        tx.setCurrency("INR");
        tx.setStatus("PENDING");
        return paymentRepository.save(tx);
    }

    @Test
    void missingRazorpayCredentialsRejectsOrderCreation() {
        assertThrows(com.randomthinkinggame.exception.ServiceUnavailableException.class, () -> paymentService.createOrder(user.getId(), "MONTHLY"));
    }

    @Test
    void invalidPlanRejectsOrderCreation() {
        assertThrows(BadRequestException.class, () -> paymentService.createOrder(user.getId(), "INVALID_PLAN"));
    }

    @Test
    void validSignatureActivatesEntitlementAndRejectsDuplicateVerification() {
        String orderId = "order_mock_" + UUID.randomUUID().toString().substring(0, 8);
        seedPendingTx(orderId, "MONTHLY", 9900L);

        String paymentId = "pay_mock_999";
        String validSig = RazorpayPaymentService.hmacSha256(orderId + "|" + paymentId, "test_secret_xyz");

        Map<String, Object> entitlement = paymentService.verifyPayment(user.getId(), orderId, paymentId, validSig);
        assertTrue((Boolean) entitlement.get("active"));
        assertNotNull(entitlement.get("expiresAt"));

        // Duplicate verification must be rejected
        assertThrows(BadRequestException.class, () ->
                paymentService.verifyPayment(user.getId(), orderId, paymentId, validSig));
    }

    @Test
    void invalidSignatureFailsPaymentAndDoesNotGrantEntitlement() {
        String orderId = "order_mock_" + UUID.randomUUID().toString().substring(0, 8);
        seedPendingTx(orderId, "MONTHLY", 9900L);

        assertThrows(BadRequestException.class, () ->
                paymentService.verifyPayment(user.getId(), orderId, "pay_bad", "invalid_signature"));

        assertFalse(paymentService.hasValidPremiumEntitlement(user.getId()));
    }

    @Test
    void webhookVerifiesSignatureAndDeduplicatesEvents() {
        String orderId = "order_wh_" + UUID.randomUUID().toString().substring(0, 8);
        seedPendingTx(orderId, "MONTHLY", 9900L);

        String payload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_wh_1\",\"order_id\":\"" + orderId + "\"}}}}";
        String sig = RazorpayPaymentService.hmacSha256(payload, "whsec_test_123");

        // Invalid signature rejected
        assertThrows(BadRequestException.class, () ->
                paymentService.handleWebhook("bad_sig", "evt_1", payload));

        // Valid webhook activates entitlement
        paymentService.handleWebhook(sig, "evt_1", payload);
        assertTrue(paymentService.hasValidPremiumEntitlement(user.getId()));
        LocalDateTime firstExpiry = (LocalDateTime) paymentService.getEntitlementStatus(user.getId()).get("expiresAt");

        // Duplicate webhook event does not extend expiry twice
        paymentService.handleWebhook(sig, "evt_1", payload);
        LocalDateTime secondExpiry = (LocalDateTime) paymentService.getEntitlementStatus(user.getId()).get("expiresAt");
        assertEquals(firstExpiry, secondExpiry);
    }

    @Test
    void expiredEntitlementDeniesPremiumAccess() {
        PremiumEntitlement ent = new PremiumEntitlement();
        ent.setPlayer(user);
        ent.setPlanCode("MONTHLY");
        ent.setActive(true);
        ent.setExpiresAt(LocalDateTime.now().minusDays(1));
        entitlementRepository.save(ent);

        assertFalse(paymentService.hasValidPremiumEntitlement(user.getId()));
    }

    @Test
    void ownershipMismatchAndReusedPaymentIdAreRejected() {
        Player otherUser = playerRepository.save(new Player("other_" + UUID.randomUUID().toString().substring(0, 6),
                "other_" + UUID.randomUUID().toString().substring(0, 6) + "@test.com", "pass", "PLAYER"));

        String order1 = "order_own_1_" + UUID.randomUUID().toString().substring(0, 6);
        seedPendingTx(order1, "MONTHLY", 9900L);
        String sig1 = RazorpayPaymentService.hmacSha256(order1 + "|pay_reused_1", "test_secret_xyz");

        // Another player cannot verify user's order
        assertThrows(BadRequestException.class, () ->
                paymentService.verifyPayment(otherUser.getId(), order1, "pay_reused_1", sig1));

        // Owner verifies order1 with pay_reused_1
        paymentService.verifyPayment(user.getId(), order1, "pay_reused_1", sig1);

        // Reusing pay_reused_1 on order2 must be rejected
        String order2 = "order_own_2_" + UUID.randomUUID().toString().substring(0, 6);
        seedPendingTx(order2, "MONTHLY", 9900L);
        String sig2 = RazorpayPaymentService.hmacSha256(order2 + "|pay_reused_1", "test_secret_xyz");
        assertThrows(BadRequestException.class, () ->
                paymentService.verifyPayment(user.getId(), order2, "pay_reused_1", sig2));
    }
}
