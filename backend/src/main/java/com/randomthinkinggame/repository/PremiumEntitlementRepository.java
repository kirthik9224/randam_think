package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.PremiumEntitlement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PremiumEntitlementRepository extends JpaRepository<PremiumEntitlement, Long> {
    Optional<PremiumEntitlement> findFirstByPlayerIdAndActiveTrueOrderByGrantedAtDesc(Long playerId);
    boolean existsByPlayerIdAndActiveTrue(Long playerId);
}
