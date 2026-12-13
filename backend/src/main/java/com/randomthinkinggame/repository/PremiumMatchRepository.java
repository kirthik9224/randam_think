package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.PremiumMatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface PremiumMatchRepository extends JpaRepository<PremiumMatch, Long> {
    Optional<PremiumMatch> findByMatchCode(String matchCode);

    @Query("SELECT m FROM PremiumMatch m WHERE m.player1.id = :playerId OR m.player2.id = :playerId ORDER BY m.createdAt DESC")
    List<PremiumMatch> findByPlayerId(Long playerId);

    List<PremiumMatch> findByStatusOrderByCreatedAtDesc(String status);
}
