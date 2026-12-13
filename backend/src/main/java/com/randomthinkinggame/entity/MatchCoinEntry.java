package com.randomthinkinggame.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "match_coin_entries", uniqueConstraints = {
    @UniqueConstraint(name = "uk_match_player_entry", columnNames = {"match_reference", "player_id"})
})
public class MatchCoinEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_reference", nullable = false, length = 80)
    private String matchReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Column(name = "coins_spent", nullable = false)
    private long coinsSpent;

    @Column(nullable = false, length = 20)
    private String status = "DEDUCTED"; // DEDUCTED, REFUNDED

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public MatchCoinEntry() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMatchReference() { return matchReference; }
    public void setMatchReference(String matchReference) { this.matchReference = matchReference; }

    public Player getPlayer() { return player; }
    public void setPlayer(Player player) { this.player = player; }

    public long getCoinsSpent() { return coinsSpent; }
    public void setCoinsSpent(long coinsSpent) { this.coinsSpent = coinsSpent; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
