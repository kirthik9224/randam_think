package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.MatchCoinEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface MatchCoinEntryRepository extends JpaRepository<MatchCoinEntry, Long> {
    Optional<MatchCoinEntry> findByMatchReferenceAndPlayerId(String matchReference, Long playerId);
}
