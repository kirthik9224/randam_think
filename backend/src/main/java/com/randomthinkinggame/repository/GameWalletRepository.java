package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.GameWallet;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface GameWalletRepository extends JpaRepository<GameWallet, Long> {
    Optional<GameWallet> findByPlayerId(Long playerId);
}
