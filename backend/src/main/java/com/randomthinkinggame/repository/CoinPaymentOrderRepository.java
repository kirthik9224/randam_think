package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.CoinPaymentOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CoinPaymentOrderRepository extends JpaRepository<CoinPaymentOrder, Long> {
    Optional<CoinPaymentOrder> findByRazorpayOrderId(String razorpayOrderId);
    boolean existsByRazorpayPaymentId(String razorpayPaymentId);
    List<CoinPaymentOrder> findByPlayerIdOrderByCreatedAtDesc(Long playerId);
    List<CoinPaymentOrder> findByStatusOrderByCreatedAtDesc(String status);
}
