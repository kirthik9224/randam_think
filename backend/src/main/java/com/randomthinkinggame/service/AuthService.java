package com.randomthinkinggame.service;

import com.randomthinkinggame.dto.AuthResponse;
import com.randomthinkinggame.dto.LoginRequest;
import com.randomthinkinggame.dto.RegisterRequest;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.exception.ResourceNotFoundException;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final PlayerRepository playerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Autowired
    public AuthService(PlayerRepository playerRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.playerRepository = playerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        if (playerRepository.existsByEmail(request.getEmail().trim().toLowerCase())) {
            throw new BadRequestException("Email is already registered");
        }

        if (playerRepository.existsByUsername(request.getUsername().trim())) {
            throw new BadRequestException("Username is already taken");
        }

        String role = "PLAYER";

        Player player = new Player(
                request.getUsername().trim(),
                request.getEmail().trim().toLowerCase(),
                passwordEncoder.encode(request.getPassword()),
                role
        );

        Player saved = playerRepository.save(player);
        AuthResponse res = new AuthResponse(saved.getId(), saved.getUsername(), saved.getEmail(), saved.getRole(), "Registration successful");
        res.setToken(jwtService.generateToken(saved.getId(), saved.getUsername(), saved.getRole()));
        return res;
    }

    public AuthResponse login(LoginRequest request) {
        String identifier = request.getEmail() != null ? request.getEmail().trim() : "";
        if (identifier.isEmpty()) {
            throw new BadRequestException("Email or username is required");
        }

        Player player = playerRepository.findByEmail(identifier.toLowerCase())
                .or(() -> playerRepository.findByUsername(identifier))
                .orElseThrow(() -> new ResourceNotFoundException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), player.getPassword())) {
            throw new BadRequestException("Invalid email or password");
        }

        AuthResponse res = new AuthResponse(player.getId(), player.getUsername(), player.getEmail(), player.getRole(), "Login successful");
        res.setToken(jwtService.generateToken(player.getId(), player.getUsername(), player.getRole()));
        return res;
    }

    @Transactional
    public AuthResponse guestLogin(String nickname) {
        int rand = (int) (Math.random() * 9000) + 1000;
        String uname = (nickname != null && !nickname.isBlank() && !nickname.equalsIgnoreCase("Guest Player"))
                ? nickname.trim()
                : "Guest_" + rand;

        if (playerRepository.existsByUsername(uname)) {
            uname = uname + "_" + rand;
        }

        String email = "guest_" + System.currentTimeMillis() + "_" + rand + "@randomthinkinggame.local";
        Player guest = new Player(uname, email, passwordEncoder.encode("guest-pass"), "GUEST");
        guest.setVirtualCoins(1000L);
        Player saved = playerRepository.save(guest);
        AuthResponse res = new AuthResponse(saved.getId(), saved.getUsername(), saved.getEmail(), saved.getRole(), "Guest login successful");
        res.setToken(jwtService.generateToken(saved.getId(), saved.getUsername(), saved.getRole()));
        return res;
    }

    public Player findById(Long playerId) {
        return playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found with ID: " + playerId));
    }
}
