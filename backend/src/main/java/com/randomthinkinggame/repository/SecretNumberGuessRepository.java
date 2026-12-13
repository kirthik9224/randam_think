package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.SecretNumberGuess;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SecretNumberGuessRepository extends JpaRepository<SecretNumberGuess, Long> {
    List<SecretNumberGuess> findByRoundIdOrderByAttemptNumberAsc(Long roundId);
}
