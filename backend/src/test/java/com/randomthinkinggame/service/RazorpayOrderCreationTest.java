package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.CoinPaymentOrder;
import com.randomthinkinggame.entity.PaymentTransaction;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.repository.CoinPaymentOrderRepository;
import com.randomthinkinggame.repository.PaymentTransactionRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumEntitlementRepository;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class RazorpayOrderCreationTest {

    @MockitoBean
    private RazorpayOrderGateway orderGateway;

    @Autowired
    private RazorpayPaymentService razorpayPaymentService;

    @Autowired
    private GameCoinWalletService walletService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private PaymentTransactionRepository paymentRepository;

    @Autowired
    private PremiumEntitlementRepository entitlementRepository;

    @Autowired
    private CoinPaymentOrderRepository coinOrderRepository;

    private Player createPlayer() {
        String s = UUID.randomUUID().toString().substring(0, 6);
        return playerRepository.save(new Player("ord_" + s, "ord_" + s + "@test.com", "pass", "PLAYER"));
    }

    @Test
    void premiumOrderCreationInvokesGatewayAndPersistsPendingTransaction() throws Exception {
        Player p = createPlayer();
        long beforeEntitlements = entitlementRepository.count();
        ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeyId", "rzp_test_mock_id");
        ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeySecret", "mock_secret");

        when(orderGateway.createOrder(eq("rzp_test_mock_id"), eq("mock_secret"), any(JSONObject.class)))
                .thenAnswer(inv -> {
                    JSONObject req = inv.getArgument(2);
                    assertEquals("INR", req.getString("currency"));
                    assertEquals(9900L, req.getLong("amount"));
                    return "order_mock_prem_1";
                });

        try {
            Map<String, Object> res = razorpayPaymentService.createOrder(p.getId(), "MONTHLY");
            assertEquals("order_mock_prem_1", res.get("razorpayOrderId"));
            verify(orderGateway, times(1)).createOrder(eq("rzp_test_mock_id"), eq("mock_secret"), any(JSONObject.class));
        } finally {
            ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeyId", "");
            ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeySecret", "");
        }

        PaymentTransaction tx = paymentRepository.findByRazorpayOrderId("order_mock_prem_1").orElseThrow();
        assertEquals("PENDING", tx.getStatus());
        assertEquals(p.getId(), tx.getPlayer().getId());
        assertEquals(beforeEntitlements, entitlementRepository.count());
    }

    @Test
    void premiumOrderCreationGatewayFailureDoesNotPersistTransaction() throws Exception {
        Player p = createPlayer();
        long beforeCount = paymentRepository.count();
        long beforeEntitlements = entitlementRepository.count();
        ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeyId", "rzp_test_mock_id");
        ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeySecret", "mock_secret");

        when(orderGateway.createOrder(eq("rzp_test_mock_id"), eq("mock_secret"), any(JSONObject.class)))
                .thenThrow(new RazorpayException("Sensitive SDK internal error"));

        try {
            BadRequestException ex = assertThrows(BadRequestException.class,
                    () -> razorpayPaymentService.createOrder(p.getId(), "MONTHLY"));
            assertFalse(ex.getMessage().contains("Sensitive SDK"));
            assertEquals("Unable to initiate payment order. Please try again later.", ex.getMessage());
        } finally {
            ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeyId", "");
            ReflectionTestUtils.setField(razorpayPaymentService, "razorpayKeySecret", "");
        }

        assertEquals(beforeCount, paymentRepository.count());
        assertEquals(beforeEntitlements, entitlementRepository.count());
    }

    @Test
    void coinOrderCreationInvokesGatewayAndPersistsPendingOrder() throws Exception {
        Player p = createPlayer();
        ReflectionTestUtils.setField(walletService, "razorpayKeyId", "rzp_test_mock_id");
        ReflectionTestUtils.setField(walletService, "razorpayKeySecret", "mock_secret");

        when(orderGateway.createOrder(eq("rzp_test_mock_id"), eq("mock_secret"), any(JSONObject.class)))
                .thenAnswer(inv -> {
                    JSONObject req = inv.getArgument(2);
                    assertEquals("INR", req.getString("currency"));
                    assertEquals(5000L, req.getLong("amount"));
                    return "order_mock_coin_1";
                });

        try {
            Map<String, Object> res = walletService.createCoinOrder(p.getId(), "PACK_500");
            assertEquals("order_mock_coin_1", res.get("razorpayOrderId"));
            verify(orderGateway, times(1)).createOrder(eq("rzp_test_mock_id"), eq("mock_secret"), any(JSONObject.class));
        } finally {
            ReflectionTestUtils.setField(walletService, "razorpayKeyId", "");
            ReflectionTestUtils.setField(walletService, "razorpayKeySecret", "test_concurrency_secret");
        }

        CoinPaymentOrder order = coinOrderRepository.findByRazorpayOrderId("order_mock_coin_1").orElseThrow();
        assertEquals("PENDING", order.getStatus());
        assertEquals(5000L, order.getAmountInPaise());
        assertEquals(500L, order.getCoinAmount());
        assertEquals(p.getId(), order.getPlayer().getId());
        assertEquals(0L, walletService.getOrCreateWallet(p.getId()).getBalance());
    }

    @Test
    void coinOrderCreationGatewayFailureDoesNotCreditWalletOrPersistOrder() throws Exception {
        Player p = createPlayer();
        long beforeOrders = coinOrderRepository.count();
        ReflectionTestUtils.setField(walletService, "razorpayKeyId", "rzp_test_mock_id");
        ReflectionTestUtils.setField(walletService, "razorpayKeySecret", "mock_secret");

        when(orderGateway.createOrder(eq("rzp_test_mock_id"), eq("mock_secret"), any(JSONObject.class)))
                .thenThrow(new RazorpayException("Sensitive SDK internal error"));

        try {
            BadRequestException ex = assertThrows(BadRequestException.class,
                    () -> walletService.createCoinOrder(p.getId(), "PACK_500"));
            assertFalse(ex.getMessage().contains("Sensitive SDK"));
            assertEquals("Unable to initiate payment order. Please try again later.", ex.getMessage());
        } finally {
            ReflectionTestUtils.setField(walletService, "razorpayKeyId", "");
            ReflectionTestUtils.setField(walletService, "razorpayKeySecret", "test_concurrency_secret");
        }

        assertEquals(beforeOrders, coinOrderRepository.count());
        assertEquals(0L, walletService.getOrCreateWallet(p.getId()).getBalance());
    }
}
