package com.randomthinkinggame.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "secret_number_rounds", uniqueConstraints = {
    @UniqueConstraint(name = "uk_match_round", columnNames = {"match_id", "round_number"})
})
public class SecretNumberRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private PremiumMatch match;

    @Column(name = "round_number", nullable = false)
    private int roundNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "setter_id", nullable = false)
    private Player setter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "guesser_id", nullable = false)
    private Player guesser;

    // Never serialized to DTOs before round is completed!
    @Column(name = "secret_number")
    private Integer secretNumber;

    @Column(name = "secret_locked", nullable = false)
    private boolean secretLocked = false;

    @Column(name = "chances_allowed", nullable = false)
    private int chancesAllowed;

    @Column(name = "attempts_used", nullable = false)
    private int attemptsUsed = 0;

    @Column(name = "guesser_won", nullable = false)
    private boolean guesserWon = false;

    @Column(name = "points_awarded", nullable = false)
    private int pointsAwarded = 0;

    @Column(nullable = false, length = 30)
    private String status = "AWAITING_SECRET"; // AWAITING_SECRET, GUESSING, COMPLETED

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "round", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("attemptNumber ASC")
    private List<SecretNumberGuess> guesses = new ArrayList<>();

    public SecretNumberRound() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public PremiumMatch getMatch() { return match; }
    public void setMatch(PremiumMatch match) { this.match = match; }

    public int getRoundNumber() { return roundNumber; }
    public void setRoundNumber(int roundNumber) { this.roundNumber = roundNumber; }

    public Player getSetter() { return setter; }
    public void setSetter(Player setter) { this.setter = setter; }

    public Player getGuesser() { return guesser; }
    public void setGuesser(Player guesser) { this.guesser = guesser; }

    public Integer getSecretNumber() { return secretNumber; }
    public void setSecretNumber(Integer secretNumber) { this.secretNumber = secretNumber; }

    public boolean isSecretLocked() { return secretLocked; }
    public void setSecretLocked(boolean secretLocked) { this.secretLocked = secretLocked; }

    public int getChancesAllowed() { return chancesAllowed; }
    public void setChancesAllowed(int chancesAllowed) { this.chancesAllowed = chancesAllowed; }

    public int getAttemptsUsed() { return attemptsUsed; }
    public void setAttemptsUsed(int attemptsUsed) { this.attemptsUsed = attemptsUsed; }

    public boolean isGuesserWon() { return guesserWon; }
    public void setGuesserWon(boolean guesserWon) { this.guesserWon = guesserWon; }

    public int getPointsAwarded() { return pointsAwarded; }
    public void setPointsAwarded(int pointsAwarded) { this.pointsAwarded = pointsAwarded; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getLockedAt() { return lockedAt; }
    public void setLockedAt(LocalDateTime lockedAt) { this.lockedAt = lockedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public List<SecretNumberGuess> getGuesses() { return guesses; }
    public void setGuesses(List<SecretNumberGuess> guesses) { this.guesses = guesses; }
}
