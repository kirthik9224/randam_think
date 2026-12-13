package com.randomthinkinggame.repository;

import com.randomthinkinggame.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByRazorpayOrderId(String razorpayOrderId);
    boolean existsByRazorpayPaymentId(String razorpayPaymentId);
    boolean existsByWebhookEventId(String webhookEventId);
    List<PaymentTransaction> findByPlayerIdOrderByCreatedAtDesc(Long playerId);
}
