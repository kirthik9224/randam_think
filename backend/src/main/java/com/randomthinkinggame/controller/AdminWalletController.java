package com.randomthinkinggame.controller;

import com.randomthinkinggame.dto.ApiResponse;
import com.randomthinkinggame.entity.CoinPackage;
import com.randomthinkinggame.entity.CoinPaymentOrder;
import com.randomthinkinggame.repository.CoinPackageRepository;
import com.randomthinkinggame.repository.CoinPaymentOrderRepository;
import com.randomthinkinggame.repository.GameWalletRepository;
import com.randomthinkinggame.service.GameCoinWalletService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/wallet")
public class AdminWalletController {

    private final GameCoinWalletService walletService;
    private final GameWalletRepository walletRepository;
    private final CoinPaymentOrderRepository orderRepository;
    private final CoinPackageRepository packageRepository;

    public AdminWalletController(
            GameCoinWalletService walletService,
            GameWalletRepository walletRepository,
            CoinPaymentOrderRepository orderRepository,
            CoinPackageRepository packageRepository) {
        this.walletService = walletService;
        this.walletRepository = walletRepository;
        this.orderRepository = orderRepository;
        this.packageRepository = packageRepository;
    }

    @GetMapping("/balances")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getAllBalances() {
        List<Map<String, Object>> list = walletRepository.findAll().stream()
                .map(w -> Map.<String, Object>of(
                        "playerId", w.getPlayer().getId(),
                        "username", w.getPlayer().getUsername(),
                        "balance", w.getBalance()
                )).toList();
        return ResponseEntity.ok(ApiResponse.ok("All player wallet balances", list));
    }

    @GetMapping("/orders")
    public ResponseEntity<ApiResponse<List<CoinPaymentOrder>>> getOrders(@RequestParam(required = false) String status) {
        List<CoinPaymentOrder> orders = (status != null && !status.isBlank())
                ? orderRepository.findByStatusOrderByCreatedAtDesc(status.toUpperCase())
                : orderRepository.findAll();
        return ResponseEntity.ok(ApiResponse.ok("Coin payment orders", orders));
    }

    @PostMapping("/adjust")
    public ResponseEntity<ApiResponse<Map<String, Object>>> adjustBalance(@RequestBody Map<String, Object> body) {
        Long playerId = Long.valueOf(body.get("playerId").toString());
        long delta = Long.parseLong(body.get("delta").toString());
        String reason = body.get("reason").toString();
        long newBalance = walletService.adminAdjustBalance(playerId, delta, reason);
        return ResponseEntity.ok(ApiResponse.ok("Wallet adjusted", Map.of("balance", newBalance)));
    }

    @PostMapping("/packages")
    public ResponseEntity<ApiResponse<CoinPackage>> savePackage(@RequestBody CoinPackage pkg) {
        return ResponseEntity.ok(ApiResponse.ok("Coin package saved", packageRepository.save(pkg)));
    }
}
