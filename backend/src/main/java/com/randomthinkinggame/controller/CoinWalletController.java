package com.randomthinkinggame.controller;

import com.randomthinkinggame.dto.CoinWalletDTO;
import com.randomthinkinggame.dto.PurchaseRequest;
import com.randomthinkinggame.service.CoinWalletService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/wallet")
public class CoinWalletController {

    private final CoinWalletService coinWalletService;

    @Autowired
    public CoinWalletController(CoinWalletService coinWalletService) {
        this.coinWalletService = coinWalletService;
    }

    private Long requireOwnedRegisteredPlayer(Long pathPlayerId, Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean isGuest = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_GUEST".equalsIgnoreCase(a.getAuthority()));
        if (isGuest) {
            throw new AccessDeniedException("Guests cannot access persistent wallets");
        }
        Long authPlayerId = (Long) authentication.getPrincipal();
        if (!authPlayerId.equals(pathPlayerId)) {
            throw new AccessDeniedException("Forbidden: cannot access another player's wallet");
        }
        return authPlayerId;
    }

    @GetMapping("/{playerId}")
    public ResponseEntity<CoinWalletDTO> getWallet(@PathVariable Long playerId, Authentication authentication) {
        Long authId = requireOwnedRegisteredPlayer(playerId, authentication);
        return ResponseEntity.ok(coinWalletService.getWallet(authId));
    }

    @PostMapping("/{playerId}/daily-login")
    public ResponseEntity<Map<String, Object>> claimDailyLogin(@PathVariable Long playerId, Authentication authentication) {
        Long authId = requireOwnedRegisteredPlayer(playerId, authentication);
        return ResponseEntity.ok(coinWalletService.claimDailyLogin(authId));
    }

    @PostMapping("/{playerId}/daily-challenge")
    public ResponseEntity<Map<String, Object>> claimDailyChallenge(@PathVariable Long playerId, Authentication authentication) {
        Long authId = requireOwnedRegisteredPlayer(playerId, authentication);
        return ResponseEntity.ok(coinWalletService.claimDailyChallenge(authId));
    }

    @PostMapping("/{playerId}/purchase")
    public ResponseEntity<Map<String, Object>> purchaseItem(
            @PathVariable Long playerId,
            @Valid @RequestBody PurchaseRequest request,
            Authentication authentication) {
        Long authId = requireOwnedRegisteredPlayer(playerId, authentication);
        return ResponseEntity.ok(coinWalletService.purchaseItem(authId, request.getItemId()));
    }
}
