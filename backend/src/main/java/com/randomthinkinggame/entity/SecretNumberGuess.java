package com.randomthinkinggame.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "secret_number_guesses")
public class SecretNumberGuess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private SecretNumberRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Column(name = "guess_value", nullable = false)
    private int guessValue;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Column(nullable = false, length = 20)
    private String hint; // TOO_LOW, TOO_HIGH, CORRECT

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public SecretNumberGuess() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public SecretNumberRound getRound() { return round; }
    public void setRound(SecretNumberRound round) { this.round = round; }

    public Player getPlayer() { return player; }
    public void setPlayer(Player player) { this.player = player; }

    public int getGuessValue() { return guessValue; }
    public void setGuessValue(int guessValue) { this.guessValue = guessValue; }

    public int getAttemptNumber() { return attemptNumber; }
    public void setAttemptNumber(int attemptNumber) { this.attemptNumber = attemptNumber; }

    public String getHint() { return hint; }
    public void setHint(String hint) { this.hint = hint; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
