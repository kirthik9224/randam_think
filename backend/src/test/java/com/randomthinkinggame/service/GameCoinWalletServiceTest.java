package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.CoinPaymentOrder;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.repository.CoinPaymentOrderRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = {
    "razorpay.key.id=",
    "razorpay.key.secret=test_wallet_secret"
})
class GameCoinWalletServiceTest {

    @Autowired
    private GameCoinWalletService walletService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private CoinPaymentOrderRepository orderRepository;

    private Player player;
    private Player guest;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 6);
        player = playerRepository.save(new Player("w_p_" + s, "wp_" + s + "@test.com", "pass", "PLAYER"));
        guest = playerRepository.save(new Player("w_g_" + s, "wg_" + s + "@test.com", "pass", "GUEST"));
    }

    @Test
    void guestCannotHavePersistentWallet() {
        assertThrows(BadRequestException.class, () -> walletService.getOrCreateWallet(guest.getId()));
    }

    @Test
    void verifiedPaymentCreditsCoinsAndRejectsDuplicate() {
        String orderId = "order_coin_" + UUID.randomUUID().toString().substring(0, 8);
        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(player);
        order.setPackageCode("PACK_500");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(5000L);
        order.setCoinAmount(500L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        String paymentId = "pay_coin_123";
        String sig = RazorpayPaymentService.hmacSha256(orderId + "|" + paymentId, "test_wallet_secret");

        Map<String, Object> res = walletService.verifyCoinPayment(player.getId(), orderId, paymentId, sig);
        assertEquals(500L, res.get("balance"));

        assertThrows(BadRequestException.class, () ->
                walletService.verifyCoinPayment(player.getId(), orderId, paymentId, sig));
    }

    @Test
    void spendAndRefundPreventDuplicatesAndNegativeBalance() {
        walletService.adminAdjustBalance(player.getId(), 200L, "Test seed");
        assertEquals(100L, walletService.spendCoins(player.getId(), 100L, "MATCH-1", "Entry"));

        // Duplicate match entry rejected
        assertThrows(BadRequestException.class, () ->
                walletService.spendCoins(player.getId(), 100L, "MATCH-1", "Entry"));

        // Insufficient balance rejected
        assertThrows(BadRequestException.class, () ->
                walletService.spendCoins(player.getId(), 500L, "MATCH-2", "Entry"));

        // Refund restores balance once
        assertEquals(200L, walletService.refundCoins(player.getId(), "MATCH-1", "Match failed"));
        assertThrows(BadRequestException.class, () ->
                walletService.refundCoins(player.getId(), "MATCH-1", "Duplicate refund"));
    }

    @Test
    void failedPaymentAndOwnershipMismatchNeverCreditCoins() {
        String orderId = "order_fail_" + UUID.randomUUID().toString().substring(0, 8);
        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(player);
        order.setPackageCode("PACK_1000");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(10000L);
        order.setCoinAmount(1000L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        Player other = playerRepository.save(new Player("w_other_" + UUID.randomUUID().toString().substring(0, 6),
                "wother_" + UUID.randomUUID().toString().substring(0, 6) + "@test.com", "pass", "PLAYER"));
        String validSig = RazorpayPaymentService.hmacSha256(orderId + "|pay_fail_1", "test_wallet_secret");

        // Ownership mismatch rejected
        assertThrows(BadRequestException.class, () ->
                walletService.verifyCoinPayment(other.getId(), orderId, "pay_fail_1", validSig));

        // Invalid signature rejected & 0 coins credited
        assertThrows(BadRequestException.class, () ->
                walletService.verifyCoinPayment(player.getId(), orderId, "pay_fail_1", "bad_sig"));

        assertEquals(0L, walletService.getOrCreateWallet(player.getId()).getBalance());
        assertEquals(0, walletService.getTransactions(player.getId()).size());
    }
}
