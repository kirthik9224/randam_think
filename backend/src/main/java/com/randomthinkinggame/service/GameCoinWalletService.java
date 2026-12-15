package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.*;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.exception.ResourceNotFoundException;
import com.randomthinkinggame.exception.ServiceUnavailableException;
import com.randomthinkinggame.repository.*;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import jakarta.annotation.PostConstruct;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class GameCoinWalletService {

    private final GameWalletRepository walletRepository;
    private final CoinPackageRepository packageRepository;
    private final WalletTransactionRepository txRepository;
    private final CoinPaymentOrderRepository orderRepository;
    private final MatchCoinEntryRepository entryRepository;
    private final PlayerRepository playerRepository;
    private final PremiumMatchRepository matchRepository;
    private final RazorpayOrderGateway orderGateway;

    @Value("${razorpay.key.id:}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret:}")
    private String razorpayKeySecret;

    public GameCoinWalletService(
            GameWalletRepository walletRepository,
            CoinPackageRepository packageRepository,
            WalletTransactionRepository txRepository,
            CoinPaymentOrderRepository orderRepository,
            MatchCoinEntryRepository entryRepository,
            PlayerRepository playerRepository,
            PremiumMatchRepository matchRepository,
            RazorpayOrderGateway orderGateway) {
        this.walletRepository = walletRepository;
        this.packageRepository = packageRepository;
        this.txRepository = txRepository;
        this.orderRepository = orderRepository;
        this.entryRepository = entryRepository;
        this.playerRepository = playerRepository;
        this.matchRepository = matchRepository;
        this.orderGateway = orderGateway;
    }

    @PostConstruct
    public void seedDefaultPackages() {
        if (packageRepository.count() == 0) {
            packageRepository.saveAll(List.of(
                    new CoinPackage("PACK_500", "Starter Pack (500 Coins)", 5000L, 500L),
                    new CoinPackage("PACK_1000", "Player Pack (1,000 Coins)", 10000L, 1000L),
                    new CoinPackage("PACK_2500", "Pro Pack (2,500 Coins)", 25000L, 2500L),
                    new CoinPackage("PACK_5000", "Arena Pack (5,000 Coins)", 50000L, 5000L),
                    new CoinPackage("PACK_10000", "Champion Pack (10,000 Coins)", 100000L, 10000L)
            ));
        }
    }

    public List<CoinPackage> getActivePackages() {
        return packageRepository.findByActiveTrueOrderByPriceInPaiseAsc();
    }

    @Transactional
    public GameWallet getOrCreateWallet(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found"));
        if ("GUEST".equalsIgnoreCase(player.getRole())) {
            throw new BadRequestException("Guests cannot maintain a persistent Game Coin wallet. Please register or login.");
        }
        return walletRepository.findByPlayerId(playerId)
                .orElseGet(() -> walletRepository.save(new GameWallet(player, 0L)));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTransactions(Long playerId) {
        GameWallet wallet = walletRepository.findByPlayerId(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));
        return txRepository.findByWalletIdOrderByCreatedAtDesc(wallet.getId()).stream()
                .map(t -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", t.getId());
                    m.put("type", t.getType());
                    m.put("amount", t.getAmount());
                    m.put("balanceAfter", t.getBalanceAfter());
                    m.put("referenceId", t.getReferenceId());
                    m.put("description", t.getDescription());
                    m.put("createdAt", t.getCreatedAt());
                    return m;
                }).toList();
    }

    @Transactional
    public Map<String, Object> createCoinOrder(Long playerId, String packageCode) {
        GameWallet wallet = getOrCreateWallet(playerId);
        CoinPackage pkg = packageRepository.findByPackageCodeAndActiveTrue(packageCode)
                .orElseThrow(() -> new BadRequestException("Invalid or inactive coin package: " + packageCode));

        if (razorpayKeyId == null || razorpayKeyId.isBlank() || razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            throw new ServiceUnavailableException("Payment services are currently unavailable.");
        }

        String razorpayOrderId;
        try {
            JSONObject req = new JSONObject();
            req.put("amount", pkg.getPriceInPaise());
            req.put("currency", pkg.getCurrency());
            req.put("receipt", "coin_" + playerId + "_" + System.currentTimeMillis());
            razorpayOrderId = orderGateway.createOrder(razorpayKeyId, razorpayKeySecret, req);
        } catch (RazorpayException e) {
            throw new BadRequestException("Unable to initiate payment order. Please try again later.");
        }

        CoinPaymentOrder orderEntity = new CoinPaymentOrder();
        orderEntity.setPlayer(wallet.getPlayer());
        orderEntity.setPackageCode(pkg.getPackageCode());
        orderEntity.setRazorpayOrderId(razorpayOrderId);
        orderEntity.setAmountInPaise(pkg.getPriceInPaise());
        orderEntity.setCoinAmount(pkg.getCoinAmount());
        orderEntity.setCurrency(pkg.getCurrency());
        orderEntity.setStatus("PENDING");
        orderRepository.save(orderEntity);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("razorpayOrderId", razorpayOrderId);
        res.put("amountInPaise", pkg.getPriceInPaise());
        res.put("coinAmount", pkg.getCoinAmount());
        res.put("currency", pkg.getCurrency());
        res.put("packageCode", pkg.getPackageCode());
        res.put("razorpayKeyId", razorpayKeyId);
        return res;
    }

    @Transactional
    public Map<String, Object> verifyCoinPayment(Long playerId, String orderId, String paymentId, String signature) {
        if (razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            throw new ServiceUnavailableException("Payment services are currently unavailable.");
        }
        CoinPaymentOrder order = orderRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Coin order not found"));

        if (!order.getPlayer().getId().equals(playerId)) {
            throw new BadRequestException("Order does not belong to this player.");
        }
        if ("PAID".equals(order.getStatus())) {
            throw new BadRequestException("Order has already been credited.");
        }
        if (orderRepository.existsByRazorpayPaymentId(paymentId)) {
            throw new BadRequestException("Payment ID has already been used.");
        }

        String expected = RazorpayPaymentService.hmacSha256(orderId + "|" + paymentId, razorpayKeySecret);
        if (!RazorpayPaymentService.constantTimeEquals(expected, signature)) {
            order.setStatus("FAILED");
            orderRepository.save(order);
            throw new BadRequestException("Invalid payment signature.");
        }

        order.setRazorpayPaymentId(paymentId);
        order.setStatus("PAID");
        order.setVerifiedAt(LocalDateTime.now());
        orderRepository.save(order);

        GameWallet wallet = getOrCreateWallet(playerId);
        long newBalance = wallet.getBalance() + order.getCoinAmount();
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        recordLedger(wallet, "CREDIT", order.getCoinAmount(), paymentId, "Purchased " + order.getPackageCode());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("balance", newBalance);
        res.put("credited", order.getCoinAmount());
        res.put("status", "PAID");
        return res;
    }

    @Transactional
    public long spendCoins(Long playerId, long amount, String matchReference, String description) {
        if (amount <= 0) {
            throw new BadRequestException("Spend amount must be positive.");
        }
        if (matchReference != null && !matchReference.isBlank()
                && entryRepository.findByMatchReferenceAndPlayerId(matchReference, playerId).isPresent()) {
            throw new BadRequestException("Duplicate entry deduction for " + matchReference);
        }

        GameWallet wallet = getOrCreateWallet(playerId);
        if (wallet.getBalance() < amount) {
            throw new BadRequestException("Insufficient Game Coins. Required: " + amount + ", Available: " + wallet.getBalance());
        }

        long newBalance = wallet.getBalance() - amount;
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        if (matchReference != null && !matchReference.isBlank()) {
            MatchCoinEntry entry = new MatchCoinEntry();
            entry.setMatchReference(matchReference);
            entry.setPlayer(wallet.getPlayer());
            entry.setCoinsSpent(amount);
            entry.setStatus("DEDUCTED");
            entryRepository.save(entry);
        }

        recordLedger(wallet, "DEBIT", amount, matchReference, description != null ? description : "Game entry fee");
        return newBalance;
    }

    @Transactional
    public long refundCoins(Long playerId, String matchReference, String reason) {
        MatchCoinEntry entry = entryRepository.findByMatchReferenceAndPlayerId(matchReference, playerId)
                .orElseThrow(() -> new ResourceNotFoundException("No entry deduction found for " + matchReference));

        if ("REFUNDED".equals(entry.getStatus())) {
            throw new BadRequestException("Entry has already been refunded.");
        }

        matchRepository.findByMatchCode(matchReference).ifPresent(match -> {
            if ("COMPLETED".equalsIgnoreCase(match.getStatus())) {
                throw new BadRequestException("Completed matches are not eligible for a refund.");
            }
        });

        entry.setStatus("REFUNDED");
        entryRepository.save(entry);

        GameWallet wallet = getOrCreateWallet(playerId);
        long newBalance = wallet.getBalance() + entry.getCoinsSpent();
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        recordLedger(wallet, "REFUND", entry.getCoinsSpent(), matchReference, reason != null ? reason : "Match entry refund");
        return newBalance;
    }

    @Transactional
    public long adminAdjustBalance(Long playerId, long delta, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Admin adjustment requires a reason.");
        }
        GameWallet wallet = getOrCreateWallet(playerId);
        long newBalance = wallet.getBalance() + delta;
        if (newBalance < 0) {
            throw new BadRequestException("Adjustment would result in negative balance.");
        }
        wallet.setBalance(newBalance);
        wallet.setUpdatedAt(LocalDateTime.now());
        walletRepository.save(wallet);

        recordLedger(wallet, "ADMIN_ADJUSTMENT", Math.abs(delta), "ADMIN", reason);
        return newBalance;
    }

    private void recordLedger(GameWallet wallet, String type, long amount, String ref, String desc) {
        WalletTransaction tx = new WalletTransaction();
        tx.setWallet(wallet);
        tx.setType(type);
        tx.setAmount(amount);
        tx.setBalanceAfter(wallet.getBalance());
        tx.setReferenceId(ref);
        tx.setDescription(desc);
        txRepository.save(tx);
    }
}
