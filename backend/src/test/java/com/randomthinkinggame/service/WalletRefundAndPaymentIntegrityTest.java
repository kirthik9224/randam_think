package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.CoinPaymentOrder;
import com.randomthinkinggame.entity.MatchCoinEntry;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.entity.PremiumMatch;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.exception.ResourceNotFoundException;
import com.randomthinkinggame.repository.CoinPaymentOrderRepository;
import com.randomthinkinggame.repository.MatchCoinEntryRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumMatchRepository;
import com.randomthinkinggame.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WalletRefundAndPaymentIntegrityTest {

    @Autowired
    private GameCoinWalletService walletService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private MatchCoinEntryRepository entryRepository;

    @Autowired
    private PremiumMatchRepository matchRepository;

    @Autowired
    private CoinPaymentOrderRepository orderRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private MockMvc mockMvc;

    private Player createPlayer(long initialCoins) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        Player p = playerRepository.save(new Player("ref_" + s, "ref_" + s + "@test.com", "pass", "PLAYER"));
        if (initialCoins > 0) {
            walletService.adminAdjustBalance(p.getId(), initialCoins, "Test seed");
        }
        return p;
    }

    @Test
    void genuineEligibleRefundRestoresBalanceAndLedger() {
        Player p = createPlayer(200L);
        String matchRef = "DUEL-REF-" + UUID.randomUUID().toString().substring(0, 6);

        long afterSpend = walletService.spendCoins(p.getId(), 50L, matchRef, "Duel entry");
        assertEquals(150L, afterSpend);

        long afterRefund = walletService.refundCoins(p.getId(), matchRef, "Match cancelled");
        assertEquals(200L, afterRefund);
        assertEquals(200L, walletService.getOrCreateWallet(p.getId()).getBalance());

        MatchCoinEntry entry = entryRepository.findByMatchReferenceAndPlayerId(matchRef, p.getId()).orElseThrow();
        assertEquals("REFUNDED", entry.getStatus());

        var txs = walletService.getTransactions(p.getId());
        assertEquals("REFUND", txs.get(0).get("type"));
        assertEquals(50L, ((Number) txs.get(0).get("amount")).longValue());
    }

    @Test
    void ineligibleAndDuplicateRefundsAreRejectedWithoutBalanceChange() {
        Player p = createPlayer(200L);
        String matchRef = "DUEL-DUP-" + UUID.randomUUID().toString().substring(0, 6);

        assertThrows(ResourceNotFoundException.class,
                () -> walletService.refundCoins(p.getId(), "NON-EXISTENT-MATCH", "Invalid"));

        walletService.spendCoins(p.getId(), 50L, matchRef, "Duel entry");
        walletService.refundCoins(p.getId(), matchRef, "First refund");

        assertThrows(BadRequestException.class,
                () -> walletService.refundCoins(p.getId(), matchRef, "Duplicate refund"));
        assertEquals(200L, walletService.getOrCreateWallet(p.getId()).getBalance());
    }

    @Test
    void crossUserRefundAttemptIsRejected() {
        Player userA = createPlayer(200L);
        Player userB = createPlayer(200L);
        String matchRef = "DUEL-CROSS-" + UUID.randomUUID().toString().substring(0, 6);

        walletService.spendCoins(userA.getId(), 50L, matchRef, "User A entry");

        assertThrows(ResourceNotFoundException.class,
                () -> walletService.refundCoins(userB.getId(), matchRef, "Cross-user attempt"));

        assertEquals(150L, walletService.getOrCreateWallet(userA.getId()).getBalance());
        assertEquals(200L, walletService.getOrCreateWallet(userB.getId()).getBalance());
    }

    @Test
    void nonAdminCannotCallRefundEndpointAndUsersOnlySeeOwnBalance() throws Exception {
        Player userA = createPlayer(300L);
        Player userB = createPlayer(100L);
        String tokenB = jwtService.generateToken(userB.getId(), userB.getEmail(), userB.getRole());

        mockMvc.perform(post("/api/coin-wallet/refund")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerId\":" + userA.getId() + ",\"matchReference\":\"ANY\",\"reason\":\"hack\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/coin-wallet/balance")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").value(100));
    }

    @Test
    void insufficientBalanceAndNegativeAdjustmentRollBackCleanly() {
        Player p = createPlayer(40L);
        int initialTxCount = walletService.getTransactions(p.getId()).size();

        assertThrows(BadRequestException.class,
                () -> walletService.spendCoins(p.getId(), 50L, "DUEL-FAIL-1", "Too expensive"));
        assertThrows(BadRequestException.class,
                () -> walletService.adminAdjustBalance(p.getId(), -100L, "Negative check"));

        assertEquals(40L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals(initialTxCount, walletService.getTransactions(p.getId()).size());
    }

    @Test
    void refundAfterCompletedMatchIsRejected() {
        Player p = createPlayer(200L);
        String matchRef = "DUEL-COMP-" + UUID.randomUUID().toString().substring(0, 6);

        PremiumMatch match = new PremiumMatch();
        match.setMatchCode(matchRef);
        match.setPlayer1(p);
        match.setStatus("COMPLETED");
        matchRepository.save(match);

        walletService.spendCoins(p.getId(), 50L, matchRef, "Completed duel entry");

        assertThrows(BadRequestException.class,
                () -> walletService.refundCoins(p.getId(), matchRef, "After completion"));
        assertEquals(150L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals("DEDUCTED", entryRepository.findByMatchReferenceAndPlayerId(matchRef, p.getId()).orElseThrow().getStatus());
    }

    @Test
    void verifyCoinPaymentValidSignatureCreditsWalletAtomically() {
        Player p = createPlayer(0L);
        String orderId = "order_ok_" + UUID.randomUUID().toString().substring(0, 8);
        String paymentId = "pay_ok_" + UUID.randomUUID().toString().substring(0, 8);

        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(p);
        order.setPackageCode("PACK_500");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(5000L);
        order.setCoinAmount(500L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        String sig = RazorpayPaymentService.hmacSha256(orderId + "|" + paymentId, "test_concurrency_secret");
        walletService.verifyCoinPayment(p.getId(), orderId, paymentId, sig);

        assertEquals(500L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals("PAID", orderRepository.findByRazorpayOrderId(orderId).orElseThrow().getStatus());
        assertEquals(1, walletService.getTransactions(p.getId()).size());
    }

    @Test
    void verifyCoinPaymentRejectsInvalidSignatureAndWrongOwnerWithoutCrediting() {
        Player owner = createPlayer(0L);
        Player attacker = createPlayer(0L);
        String orderId = "order_sec_" + UUID.randomUUID().toString().substring(0, 8);
        String paymentId = "pay_sec_" + UUID.randomUUID().toString().substring(0, 8);

        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(owner);
        order.setPackageCode("PACK_500");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(5000L);
        order.setCoinAmount(500L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        assertThrows(BadRequestException.class,
                () -> walletService.verifyCoinPayment(owner.getId(), orderId, paymentId, "forged_signature"));

        String validSig = RazorpayPaymentService.hmacSha256(orderId + "|" + paymentId, "test_concurrency_secret");
        assertThrows(BadRequestException.class,
                () -> walletService.verifyCoinPayment(attacker.getId(), orderId, paymentId, validSig));

        assertEquals(0L, walletService.getOrCreateWallet(owner.getId()).getBalance());
        assertEquals(0L, walletService.getOrCreateWallet(attacker.getId()).getBalance());
        assertEquals(0, walletService.getTransactions(owner.getId()).size());
    }

    @Test
    void verifyCoinPaymentRejectsDuplicateOrderAndReusedPaymentId() {
        Player p = createPlayer(0L);
        String orderId1 = "order_d1_" + UUID.randomUUID().toString().substring(0, 8);
        String orderId2 = "order_d2_" + UUID.randomUUID().toString().substring(0, 8);
        String paymentId = "pay_dup_" + UUID.randomUUID().toString().substring(0, 8);

        CoinPaymentOrder o1 = new CoinPaymentOrder();
        o1.setPlayer(p);
        o1.setPackageCode("PACK_500");
        o1.setRazorpayOrderId(orderId1);
        o1.setAmountInPaise(5000L);
        o1.setCoinAmount(500L);
        o1.setStatus("PENDING");
        orderRepository.save(o1);

        CoinPaymentOrder o2 = new CoinPaymentOrder();
        o2.setPlayer(p);
        o2.setPackageCode("PACK_500");
        o2.setRazorpayOrderId(orderId2);
        o2.setAmountInPaise(5000L);
        o2.setCoinAmount(500L);
        o2.setStatus("PENDING");
        orderRepository.save(o2);

        String sig1 = RazorpayPaymentService.hmacSha256(orderId1 + "|" + paymentId, "test_concurrency_secret");
        walletService.verifyCoinPayment(p.getId(), orderId1, paymentId, sig1);

        assertThrows(BadRequestException.class,
                () -> walletService.verifyCoinPayment(p.getId(), orderId1, paymentId, sig1));

        String sig2 = RazorpayPaymentService.hmacSha256(orderId2 + "|" + paymentId, "test_concurrency_secret");
        assertThrows(BadRequestException.class,
                () -> walletService.verifyCoinPayment(p.getId(), orderId2, paymentId, sig2));

        assertEquals(500L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals(1, walletService.getTransactions(p.getId()).size());
    }

    @Test
    void verifyCoinPaymentRejectsNonExistentOrderIdAndMismatchedPaymentId() {
        Player p = createPlayer(0L);
        String orderId = "order_edge_" + UUID.randomUUID().toString().substring(0, 8);

        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(p);
        order.setPackageCode("PACK_500");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(5000L);
        order.setCoinAmount(500L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        assertThrows(ResourceNotFoundException.class,
                () -> walletService.verifyCoinPayment(p.getId(), "order_does_not_exist", "pay_1", "sig"));

        String sigForOtherPay = RazorpayPaymentService.hmacSha256(orderId + "|pay_expected", "test_concurrency_secret");
        assertThrows(BadRequestException.class,
                () -> walletService.verifyCoinPayment(p.getId(), orderId, "pay_wrong", sigForOtherPay));

        assertEquals("PENDING", orderRepository.findByRazorpayOrderId(orderId).orElseThrow().getStatus());
        assertEquals(0L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals(0, walletService.getTransactions(p.getId()).size());
    }

    @Test
    void retryAfterFailedVerificationSucceedsExactlyOnce() {
        Player p = createPlayer(0L);
        String orderId = "order_retry_" + UUID.randomUUID().toString().substring(0, 8);
        String paymentId = "pay_retry_" + UUID.randomUUID().toString().substring(0, 8);

        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(p);
        order.setPackageCode("PACK_500");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(5000L);
        order.setCoinAmount(500L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        assertThrows(BadRequestException.class,
                () -> walletService.verifyCoinPayment(p.getId(), orderId, paymentId, "bad_sig"));
        assertEquals("PENDING", orderRepository.findByRazorpayOrderId(orderId).orElseThrow().getStatus());
        assertEquals(0L, walletService.getOrCreateWallet(p.getId()).getBalance());

        String validSig = RazorpayPaymentService.hmacSha256(orderId + "|" + paymentId, "test_concurrency_secret");
        walletService.verifyCoinPayment(p.getId(), orderId, paymentId, validSig);

        assertEquals("PAID", orderRepository.findByRazorpayOrderId(orderId).orElseThrow().getStatus());
        assertEquals(500L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals(1, walletService.getTransactions(p.getId()).size());
    }
}
