package com.randomthinkinggame.controller;

import com.randomthinkinggame.dto.ApiResponse;
import com.randomthinkinggame.entity.CoinPackage;
import com.randomthinkinggame.entity.GameWallet;
import com.randomthinkinggame.service.GameCoinWalletService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coin-wallet")
public class GameWalletController {

    private final GameCoinWalletService walletService;

    public GameWalletController(GameCoinWalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/packages")
    public ResponseEntity<ApiResponse<List<CoinPackage>>> getPackages() {
        return ResponseEntity.ok(ApiResponse.ok("Coin packages", walletService.getActivePackages()));
    }

    @GetMapping("/balance")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBalance(Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        GameWallet wallet = walletService.getOrCreateWallet(playerId);
        return ResponseEntity.ok(ApiResponse.ok("Wallet balance", Map.of("balance", wallet.getBalance())));
    }

    @GetMapping("/transactions")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getTransactions(Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        walletService.getOrCreateWallet(playerId);
        return ResponseEntity.ok(ApiResponse.ok("Wallet transactions", walletService.getTransactions(playerId)));
    }

    @PostMapping("/create-order")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createOrder(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        String packageCode = body.containsKey("packageCode") ? body.get("packageCode").toString() : "";
        return ResponseEntity.ok(ApiResponse.ok("Coin order created", walletService.createCoinOrder(playerId, packageCode)));
    }

    @PostMapping("/verify-payment")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyPayment(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        String orderId = body.get("razorpayOrderId").toString();
        String paymentId = body.get("razorpayPaymentId").toString();
        String signature = body.get("razorpaySignature").toString();
        return ResponseEntity.ok(ApiResponse.ok("Coin payment verified", walletService.verifyCoinPayment(playerId, orderId, paymentId, signature)));
    }

    @PostMapping("/spend")
    public ResponseEntity<ApiResponse<Map<String, Object>>> spend(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        long amount = Long.parseLong(body.get("amount").toString());
        String matchReference = body.containsKey("matchReference") ? body.get("matchReference").toString() : null;
        String description = body.containsKey("description") ? body.get("description").toString() : "Game entry fee";
        long newBalance = walletService.spendCoins(playerId, amount, matchReference, description);
        return ResponseEntity.ok(ApiResponse.ok("Coins deducted", Map.of("balance", newBalance)));
    }

    @PostMapping("/refund")
    public ResponseEntity<ApiResponse<Map<String, Object>>> refund(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority()));
        if (!isAdmin) {
            return ResponseEntity.status(403).body(new ApiResponse<>(false, "Forbidden: refunds are managed by server/admin only", null));
        }
        Long targetPlayerId = Long.valueOf(body.get("playerId").toString());
        String matchReference = body.get("matchReference").toString();
        String reason = body.containsKey("reason") ? body.get("reason").toString() : "Match entry refund";
        long newBalance = walletService.refundCoins(targetPlayerId, matchReference, reason);
        return ResponseEntity.ok(ApiResponse.ok("Coins refunded", Map.of("balance", newBalance)));
    }
}
