package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.CoinPaymentOrder;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.repository.CoinPaymentOrderRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WalletConcurrencyIntegrationTest {

    @Autowired
    private GameCoinWalletService walletService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private CoinPaymentOrderRepository orderRepository;

    private Player createPlayer(long initialCoins) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        Player p = playerRepository.save(new Player("conc_" + s, "conc_" + s + "@test.com", "pass", "PLAYER"));
        if (initialCoins > 0) {
            walletService.adminAdjustBalance(p.getId(), initialCoins, "Concurrency seed");
        }
        return p;
    }

    @Test
    void simultaneousDuplicatePaymentCreditsOnlyOnce() throws Exception {
        Player p = createPlayer(0L);
        String orderId = "order_c_" + UUID.randomUUID().toString().substring(0, 8);
        CoinPaymentOrder order = new CoinPaymentOrder();
        order.setPlayer(p);
        order.setPackageCode("PACK_500");
        order.setRazorpayOrderId(orderId);
        order.setAmountInPaise(5000L);
        order.setCoinAmount(500L);
        order.setStatus("PENDING");
        orderRepository.save(order);

        String sig = RazorpayPaymentService.hmacSha256(orderId + "|pay_c_1", "test_concurrency_secret");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                latch.await();
                try {
                    walletService.verifyCoinPayment(p.getId(), orderId, "pay_c_1", sig);
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }
        latch.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertEquals(1, successes);
        assertEquals(500L, walletService.getOrCreateWallet(p.getId()).getBalance());
        assertEquals(1, walletService.getTransactions(p.getId()).size());
    }

    @Test
    void simultaneousDuplicateMatchEntryDeductsOnlyOnce() throws Exception {
        Player p = createPlayer(500L);
        String matchRef = "MATCH-C-" + UUID.randomUUID().toString().substring(0, 6);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                latch.await();
                try {
                    walletService.spendCoins(p.getId(), 50L, matchRef, "Concurrent duel entry");
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }
        latch.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertEquals(1, successes);
        assertEquals(450L, walletService.getOrCreateWallet(p.getId()).getBalance());
    }

    @Test
    void concurrentDeductionsNeverProduceNegativeBalance() throws Exception {
        Player p = createPlayer(150L);

        ExecutorService pool = Executors.newFixedThreadPool(3);
        CountDownLatch latch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                latch.await();
                try {
                    walletService.spendCoins(p.getId(), 100L, "M-NEG-" + idx + "-" + UUID.randomUUID(), "Concurrent spend");
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }
        latch.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertEquals(1, successes);
        long finalBal = walletService.getOrCreateWallet(p.getId()).getBalance();
        assertTrue(finalBal >= 0L);
        assertEquals(50L, finalBal);
    }

    @Test
    void simultaneousDuplicateRefundsCreditOnlyOnce() throws Exception {
        Player p = createPlayer(500L);
        String matchRef = "MATCH-REF-" + UUID.randomUUID().toString().substring(0, 6);
        walletService.spendCoins(p.getId(), 50L, matchRef, "Entry");
        assertEquals(450L, walletService.getOrCreateWallet(p.getId()).getBalance());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                latch.await();
                try {
                    walletService.refundCoins(p.getId(), matchRef, "Match failed");
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }
        latch.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertEquals(1, successes);
        assertEquals(500L, walletService.getOrCreateWallet(p.getId()).getBalance());
        long refundCount = walletService.getTransactions(p.getId()).stream()
                .filter(t -> "REFUND".equals(t.get("type")))
                .count();
        assertEquals(1L, refundCount);
    }

    @Test
    void simultaneousIndependentDebitsMaintainExactBalanceAndLedger() throws Exception {
        Player p = createPlayer(300L);

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch latch = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                latch.await();
                try {
                    walletService.spendCoins(p.getId(), 100L, "IND-" + idx + "-" + UUID.randomUUID(), "Independent debit");
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }
        latch.countDown();
        int successes = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) successes++;
        }
        pool.shutdown();

        assertTrue(successes >= 1 && successes <= 3);
        long finalBal = walletService.getOrCreateWallet(p.getId()).getBalance();
        assertTrue(finalBal >= 0L);
        assertEquals(300L - (successes * 100L), finalBal);
        long debitCount = walletService.getTransactions(p.getId()).stream()
                .filter(t -> "DEBIT".equals(t.get("type")))
                .count();
        assertEquals(successes, debitCount);
    }
}
