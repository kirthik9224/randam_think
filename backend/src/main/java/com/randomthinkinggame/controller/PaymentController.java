package com.randomthinkinggame.controller;

import com.randomthinkinggame.config.PremiumPlanConfig.PlanDefinition;
import com.randomthinkinggame.dto.ApiResponse;
import com.randomthinkinggame.service.RazorpayPaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final RazorpayPaymentService paymentService;

    public PaymentController(RazorpayPaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<List<PlanDefinition>>> getPlans() {
        return ResponseEntity.ok(ApiResponse.ok("Available premium plans", paymentService.getAvailablePlans()));
    }

    @PostMapping("/create-order")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createOrder(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        String planCode = body.containsKey("planCode") ? body.get("planCode").toString() : "";
        return ResponseEntity.ok(ApiResponse.ok("Order created", paymentService.createOrder(playerId, planCode)));
    }

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<Map<String, Object>>> verifyPayment(
            @RequestBody Map<String, Object> body,
            Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        String orderId = body.get("razorpayOrderId").toString();
        String paymentId = body.get("razorpayPaymentId").toString();
        String signature = body.get("razorpaySignature").toString();
        return ResponseEntity.ok(ApiResponse.ok("Payment verified", paymentService.verifyPayment(playerId, orderId, paymentId, signature)));
    }

    @PostMapping("/webhook")
    public ResponseEntity<ApiResponse<String>> webhook(
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId,
            @RequestBody String rawPayload) {
        paymentService.handleWebhook(signature, eventId, rawPayload);
        return ResponseEntity.ok(ApiResponse.ok("Webhook processed", "OK"));
    }

    @GetMapping("/entitlement")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEntitlement(Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Entitlement status", paymentService.getEntitlementStatus(playerId)));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getMyHistory(Authentication authentication) {
        Long playerId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Payment history", paymentService.getHistory(playerId)));
    }

    @GetMapping("/history/{playerId}")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getHistory(
            @PathVariable Long playerId,
            Authentication authentication) {
        Long authPlayerId = (Long) authentication.getPrincipal();
        if (!authPlayerId.equals(playerId)) {
            return ResponseEntity.status(403).body(new ApiResponse<>(false, "Forbidden: cannot access another player's payment history", null));
        }
        return ResponseEntity.ok(ApiResponse.ok("Payment history", paymentService.getHistory(playerId)));
    }
}
