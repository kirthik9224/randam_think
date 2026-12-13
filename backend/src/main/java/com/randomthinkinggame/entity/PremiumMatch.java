package com.randomthinkinggame.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "premium_matches", indexes = {
    @Index(name = "idx_pmatch_code", columnList = "match_code", unique = true),
    @Index(name = "idx_pmatch_status", columnList = "status")
})
public class PremiumMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_code", nullable = false, unique = true, length = 16)
    private String matchCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player1_id", nullable = false)
    private Player player1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player2_id")
    private Player player2;

    @Column(name = "min_number", nullable = false)
    private int minNumber = 1;

    @Column(name = "max_number", nullable = false)
    private int maxNumber = 100;

    @Column(nullable = false, length = 20)
    private String difficulty = "MEDIUM"; // EASY, MEDIUM, HARD, EXPERT

    @Column(name = "chances_per_round", nullable = false)
    private int chancesPerRound = 7;

    @Column(name = "total_rounds", nullable = false)
    private int totalRounds = 14;

    @Column(name = "current_round", nullable = false)
    private int currentRound = 1;

    @Column(name = "player1_score", nullable = false)
    private int player1Score = 0;

    @Column(name = "player2_score", nullable = false)
    private int player2Score = 0;

    @Column(nullable = false, length = 30)
    private String status = "WAITING"; // WAITING, IN_PROGRESS, COMPLETED, CANCELLED

    @Column(name = "winner_id")
    private Long winnerId; // null if draw or not completed

    @Column(name = "is_draw", nullable = false)
    private boolean draw = false;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "match", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("roundNumber ASC")
    private List<SecretNumberRound> rounds = new ArrayList<>();

    public PremiumMatch() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMatchCode() { return matchCode; }
    public void setMatchCode(String matchCode) { this.matchCode = matchCode; }

    public Player getPlayer1() { return player1; }
    public void setPlayer1(Player player1) { this.player1 = player1; }

    public Player getPlayer2() { return player2; }
    public void setPlayer2(Player player2) { this.player2 = player2; }

    public int getMinNumber() { return minNumber; }
    public void setMinNumber(int minNumber) { this.minNumber = minNumber; }

    public int getMaxNumber() { return maxNumber; }
    public void setMaxNumber(int maxNumber) { this.maxNumber = maxNumber; }

    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }

    public int getChancesPerRound() { return chancesPerRound; }
    public void setChancesPerRound(int chancesPerRound) { this.chancesPerRound = chancesPerRound; }

    public int getTotalRounds() { return totalRounds; }
    public void setTotalRounds(int totalRounds) { this.totalRounds = totalRounds; }

    public int getCurrentRound() { return currentRound; }
    public void setCurrentRound(int currentRound) { this.currentRound = currentRound; }

    public int getPlayer1Score() { return player1Score; }
    public void setPlayer1Score(int player1Score) { this.player1Score = player1Score; }

    public int getPlayer2Score() { return player2Score; }
    public void setPlayer2Score(int player2Score) { this.player2Score = player2Score; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getWinnerId() { return winnerId; }
    public void setWinnerId(Long winnerId) { this.winnerId = winnerId; }

    public boolean isDraw() { return draw; }
    public void setDraw(boolean draw) { this.draw = draw; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public List<SecretNumberRound> getRounds() { return rounds; }
    public void setRounds(List<SecretNumberRound> rounds) { this.rounds = rounds; }
}
