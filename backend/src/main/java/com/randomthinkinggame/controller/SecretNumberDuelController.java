package com.randomthinkinggame.controller;

import com.randomthinkinggame.dto.ApiResponse;
import com.randomthinkinggame.service.SecretNumberDuelService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/duel")
public class SecretNumberDuelController {

    private final SecretNumberDuelService duelService;

    public SecretNumberDuelController(SecretNumberDuelService duelService) {
        this.duelService = duelService;
    }

    @PostMapping("/create")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createMatch(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long player1Id = (Long) authentication.getPrincipal();
        int minNumber = body.containsKey("minNumber") ? Integer.parseInt(body.get("minNumber").toString()) : 1;
        int maxNumber = body.containsKey("maxNumber") ? Integer.parseInt(body.get("maxNumber").toString()) : 100;
        String difficulty = body.containsKey("difficulty") ? body.get("difficulty").toString() : "MEDIUM";
        return ResponseEntity.ok(ApiResponse.ok("Duel match created", duelService.createMatch(player1Id, minNumber, maxNumber, difficulty)));
    }

    @PostMapping("/{matchCode}/join")
    public ResponseEntity<ApiResponse<Map<String, Object>>> joinMatch(
            @PathVariable String matchCode,
            Authentication authentication) {
        Long player2Id = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Joined duel match", duelService.joinMatch(matchCode, player2Id)));
    }

    @PostMapping("/{matchCode}/lock-secret")
    public ResponseEntity<ApiResponse<Map<String, Object>>> lockSecret(
            @PathVariable String matchCode,
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        int secretNumber = Integer.parseInt(body.get("secretNumber").toString());
        return ResponseEntity.ok(ApiResponse.ok("Secret number locked", duelService.lockSecret(matchCode, playerId, secretNumber)));
    }

    @PostMapping("/{matchCode}/guess")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitGuess(
            @PathVariable String matchCode,
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        int guessValue = Integer.parseInt(body.get("guessValue").toString());
        return ResponseEntity.ok(ApiResponse.ok("Guess evaluated", duelService.submitGuess(matchCode, playerId, guessValue)));
    }

    @GetMapping("/{matchCode}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMatch(@PathVariable String matchCode) {
        return ResponseEntity.ok(ApiResponse.ok("Match state", duelService.getMatchState(matchCode)));
    }

    @GetMapping("/entry-fee")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEntryFee() {
        return ResponseEntity.ok(ApiResponse.ok("Duel entry fee", Map.of("entryCoinCost", duelService.getDuelEntryCoinCost())));
    }

    @GetMapping("/open")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getOpenMatches() {
        return ResponseEntity.ok(ApiResponse.ok("Open duel matches", duelService.getOpenMatches()));
    }

    @GetMapping("/history/{playerId}")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getHistory(@PathVariable Long playerId) {
        return ResponseEntity.ok(ApiResponse.ok("Player duel history", duelService.getPlayerMatches(playerId)));
    }
}
