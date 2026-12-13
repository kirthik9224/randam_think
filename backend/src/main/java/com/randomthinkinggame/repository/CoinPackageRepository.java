package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.CoinPackage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CoinPackageRepository extends JpaRepository<CoinPackage, Long> {
    List<CoinPackage> findByActiveTrueOrderByPriceInPaiseAsc();
    Optional<CoinPackage> findByPackageCodeAndActiveTrue(String packageCode);
}
