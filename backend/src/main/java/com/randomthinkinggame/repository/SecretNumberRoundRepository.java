package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.SecretNumberRound;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SecretNumberRoundRepository extends JpaRepository<SecretNumberRound, Long> {
    Optional<SecretNumberRound> findByMatchIdAndRoundNumber(Long matchId, int roundNumber);
    List<SecretNumberRound> findByMatchIdOrderByRoundNumberAsc(Long matchId);
}
