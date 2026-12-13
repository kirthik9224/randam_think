package com.randomthinkinggame.controller;

import com.randomthinkinggame.service.MultiplayerService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;

@Controller
public class MultiplayerWsController {

    private final MultiplayerService multiplayerService;

    @Autowired
    public MultiplayerWsController(MultiplayerService multiplayerService) {
        this.multiplayerService = multiplayerService;
    }

    private Long requireSessionPlayerId(Principal principal) {
        if (principal == null || principal.getName() == null) {
            throw new IllegalStateException("Authentication required for multiplayer WebSocket actions");
        }
        return Long.valueOf(principal.getName());
    }

    @MessageMapping("/room/{roomCode}/guess")
    public void submitGuess(
            @DestinationVariable String roomCode,
            @Payload Map<String, Object> payload,
            Principal principal) {
        Long playerId = requireSessionPlayerId(principal);
        if (payload != null && payload.containsKey("guess")) {
            int guess = Integer.parseInt(payload.get("guess").toString());
            multiplayerService.submitGuess(roomCode, playerId, guess);
        }
    }

    @MessageMapping("/room/{roomCode}/ready")
    public void toggleReady(
            @DestinationVariable String roomCode,
            Principal principal) {
        Long playerId = requireSessionPlayerId(principal);
        multiplayerService.toggleReady(roomCode, playerId);
    }

    @MessageMapping("/room/{roomCode}/team")
    public void switchTeam(
            @DestinationVariable String roomCode,
            @Payload Map<String, Object> payload,
            Principal principal) {
        Long playerId = requireSessionPlayerId(principal);
        if (payload != null && payload.containsKey("team")) {
            String team = payload.get("team").toString();
            multiplayerService.switchTeam(roomCode, playerId, team);
        }
    }

    @MessageMapping("/room/{roomCode}/start")
    public void startMatch(
            @DestinationVariable String roomCode,
            Principal principal) {
        Long playerId = requireSessionPlayerId(principal);
        multiplayerService.startMatch(roomCode, playerId);
    }
}
