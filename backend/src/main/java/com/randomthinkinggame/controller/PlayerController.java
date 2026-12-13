package com.randomthinkinggame.controller;

import com.randomthinkinggame.dto.ApiResponse;
import com.randomthinkinggame.dto.PlayerProfileDTO;
import com.randomthinkinggame.dto.UpdateProfileRequest;
import com.randomthinkinggame.service.PlayerService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/players")
public class PlayerController {

    private final PlayerService playerService;

    @Autowired
    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    private void requireOwner(Long pathId, Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new AccessDeniedException("Authentication required");
        }
        Long authId = (Long) authentication.getPrincipal();
        if (!authId.equals(pathId)) {
            throw new AccessDeniedException("Forbidden: cannot access or modify another player's profile");
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlayerProfileDTO> getPlayer(@PathVariable Long id, Authentication authentication) {
        requireOwner(id, authentication);
        PlayerProfileDTO profile = playerService.getProfile(id);
        return ResponseEntity.ok(profile);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<PlayerProfileDTO>> updatePlayer(
            @PathVariable Long id,
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication) {
        requireOwner(id, authentication);
        PlayerProfileDTO updated = playerService.updateProfile(id, request);
        return ResponseEntity.ok(ApiResponse.ok("Profile updated successfully", updated));
    }
}
