package com.randomthinkinggame.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.randomthinkinggame.config.PremiumPlanConfig;
import com.randomthinkinggame.config.PremiumPlanConfig.PlanDefinition;
import com.randomthinkinggame.entity.PaymentTransaction;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.entity.PremiumEntitlement;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.exception.ResourceNotFoundException;
import com.randomthinkinggame.exception.ServiceUnavailableException;
import com.randomthinkinggame.repository.PaymentTransactionRepository;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumEntitlementRepository;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class RazorpayPaymentService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentService.class);

    private final PaymentTransactionRepository paymentRepository;
    private final PremiumEntitlementRepository entitlementRepository;
    private final PlayerRepository playerRepository;
    private final PremiumPlanConfig planConfig;
    private final ObjectMapper objectMapper;
    private final RazorpayOrderGateway orderGateway;

    @Value("${razorpay.key.id:}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret:}")
    private String razorpayKeySecret;

    @Value("${razorpay.webhook.secret:}")
    private String razorpayWebhookSecret;

    public RazorpayPaymentService(
            PaymentTransactionRepository paymentRepository,
            PremiumEntitlementRepository entitlementRepository,
            PlayerRepository playerRepository,
            PremiumPlanConfig planConfig,
            ObjectMapper objectMapper,
            RazorpayOrderGateway orderGateway) {
        this.paymentRepository = paymentRepository;
        this.entitlementRepository = entitlementRepository;
        this.playerRepository = playerRepository;
        this.planConfig = planConfig;
        this.objectMapper = objectMapper;
        this.orderGateway = orderGateway;
    }

    public List<PlanDefinition> getAvailablePlans() {
        return planConfig.getAllPlans();
    }

    @Transactional
    public Map<String, Object> createOrder(Long playerId, String planCode) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found"));
        if ("GUEST".equalsIgnoreCase(player.getRole())) {
            throw new BadRequestException("Guests cannot purchase Premium Arena passes. Please register first.");
        }

        PlanDefinition plan = planConfig.getPlan(planCode)
                .orElseThrow(() -> new BadRequestException("Unsupported or missing premium plan: " + planCode));

        if (razorpayKeyId == null || razorpayKeyId.isBlank() || razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            log.warn("Razorpay order creation blocked: missing RAZORPAY_KEY_ID or RAZORPAY_KEY_SECRET");
            throw new ServiceUnavailableException("Payment services are currently unavailable.");
        }

        String internalTxId = UUID.randomUUID().toString();
        String razorpayOrderId;
        try {
            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", plan.amountInPaise());
            orderRequest.put("currency", plan.currency());
            orderRequest.put("receipt", internalTxId.substring(0, 20));
            razorpayOrderId = orderGateway.createOrder(razorpayKeyId, razorpayKeySecret, orderRequest);
        } catch (RazorpayException e) {
            log.error("Razorpay order creation failed for player {}", playerId);
            throw new BadRequestException("Unable to initiate payment order. Please try again later.");
        }

        PaymentTransaction tx = new PaymentTransaction();
        tx.setInternalTxId(internalTxId);
        tx.setPlayer(player);
        tx.setPlanCode(plan.planCode());
        tx.setRazorpayOrderId(razorpayOrderId);
        tx.setAmountInPaise(plan.amountInPaise());
        tx.setCurrency(plan.currency());
        tx.setStatus("PENDING");
        paymentRepository.save(tx);

        log.info("Created Razorpay order {} for player {} plan {}", razorpayOrderId, playerId, plan.planCode());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("internalTxId", internalTxId);
        res.put("razorpayOrderId", razorpayOrderId);
        res.put("amountInPaise", plan.amountInPaise());
        res.put("currency", plan.currency());
        res.put("planCode", plan.planCode());
        res.put("planName", plan.name());
        res.put("description", plan.description());
        res.put("razorpayKeyId", razorpayKeyId);
        return res;
    }

    protected RazorpayClient createRazorpayClient() throws RazorpayException {
        return new RazorpayClient(razorpayKeyId, razorpayKeySecret);
    }

    @Transactional
    public Map<String, Object> verifyPayment(Long playerId, String orderId, String paymentId, String signature) {
        if (orderId == null || orderId.isBlank() || paymentId == null || paymentId.isBlank() || signature == null || signature.isBlank()) {
            throw new BadRequestException("Missing required payment verification fields.");
        }
        if (razorpayKeySecret == null || razorpayKeySecret.isBlank()) {
            throw new ServiceUnavailableException("Payment services are currently unavailable.");
        }

        PaymentTransaction tx = paymentRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        if (!tx.getPlayer().getId().equals(playerId)) {
            throw new BadRequestException("Order does not belong to this player.");
        }
        if ("PAID".equals(tx.getStatus())) {
            throw new BadRequestException("Payment has already been verified.");
        }
        if (!"PENDING".equals(tx.getStatus())) {
            throw new BadRequestException("Transaction is not in PENDING state.");
        }
        if (paymentRepository.existsByRazorpayPaymentId(paymentId)) {
            throw new BadRequestException("Payment ID has already been used.");
        }

        String expectedSignature = hmacSha256(orderId + "|" + paymentId, razorpayKeySecret);
        if (!constantTimeEquals(expectedSignature, signature)) {
            tx.setStatus("FAILED");
            tx.setFailureReason("Invalid payment signature");
            tx.setUpdatedAt(LocalDateTime.now());
            paymentRepository.save(tx);
            log.warn("Invalid payment signature for order {} player {}", orderId, playerId);
            throw new BadRequestException("Invalid payment signature.");
        }

        tx.setRazorpayPaymentId(paymentId);
        tx.setRazorpaySignature(signature);
        tx.setStatus("PAID");
        tx.setVerifiedAt(LocalDateTime.now());
        tx.setUpdatedAt(LocalDateTime.now());
        paymentRepository.save(tx);

        activateOrExtendEntitlement(tx.getPlayer(), tx.getPlanCode(), tx);
        log.info("Verified payment {} for order {} player {}", paymentId, orderId, playerId);
        return getEntitlementStatus(playerId);
    }

    @Transactional
    public void handleWebhook(String signature, String eventId, String rawPayload) {
        if (razorpayWebhookSecret == null || razorpayWebhookSecret.isBlank()) {
            log.warn("Webhook rejected: RAZORPAY_WEBHOOK_SECRET is not configured");
            throw new ServiceUnavailableException("Payment services are currently unavailable.");
        }
        if (signature == null || signature.isBlank()) {
            throw new BadRequestException("Missing X-Razorpay-Signature header.");
        }

        String expected = hmacSha256(rawPayload, razorpayWebhookSecret);
        if (!constantTimeEquals(expected, signature)) {
            log.warn("Webhook rejected: invalid signature");
            throw new BadRequestException("Invalid webhook signature.");
        }

        if (eventId != null && !eventId.isBlank() && paymentRepository.existsByWebhookEventId(eventId)) {
            log.info("Duplicate webhook event {} ignored", eventId);
            return;
        }

        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String event = root.path("event").asText("");
            JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
            String orderId = paymentEntity.path("order_id").asText("");
            String paymentId = paymentEntity.path("id").asText("");

            if (orderId.isBlank()) {
                orderId = root.path("payload").path("order").path("entity").path("id").asText("");
            }

            PaymentTransaction tx = paymentRepository.findByRazorpayOrderId(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found for webhook"));

            if (tx.isWebhookProcessed()) {
                log.info("Webhook already processed for order {}", orderId);
                return;
            }

            if ("payment.captured".equalsIgnoreCase(event) || "order.paid".equalsIgnoreCase(event)) {
                if (!"PAID".equals(tx.getStatus())) {
                    if (!paymentId.isBlank()) {
                        tx.setRazorpayPaymentId(paymentId);
                    }
                    tx.setStatus("PAID");
                    tx.setVerifiedAt(LocalDateTime.now());
                    activateOrExtendEntitlement(tx.getPlayer(), tx.getPlanCode(), tx);
                }
            } else if ("payment.failed".equalsIgnoreCase(event)) {
                if ("PENDING".equals(tx.getStatus())) {
                    tx.setStatus("FAILED");
                    tx.setFailureReason("Webhook reported payment.failed");
                }
            }

            tx.setWebhookProcessed(true);
            if (eventId != null && !eventId.isBlank()) {
                tx.setWebhookEventId(eventId);
            }
            tx.setUpdatedAt(LocalDateTime.now());
            paymentRepository.save(tx);
            log.info("Processed webhook event {} for order {}", event, orderId);
        } catch (BadRequestException | ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse webhook payload: {}", e.getMessage());
            throw new BadRequestException("Invalid webhook payload.");
        }
    }

    @Transactional(readOnly = true)
    public boolean hasValidPremiumEntitlement(Long playerId) {
        return entitlementRepository.findFirstByPlayerIdAndActiveTrueOrderByGrantedAtDesc(playerId)
                .map(PremiumEntitlement::isCurrentlyValid)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getEntitlementStatus(Long playerId) {
        Optional<PremiumEntitlement> ent = entitlementRepository.findFirstByPlayerIdAndActiveTrueOrderByGrantedAtDesc(playerId)
                .filter(PremiumEntitlement::isCurrentlyValid);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("active", ent.isPresent());
        res.put("planCode", ent.map(PremiumEntitlement::getPlanCode).orElse(null));
        res.put("grantedAt", ent.map(PremiumEntitlement::getGrantedAt).orElse(null));
        res.put("expiresAt", ent.map(PremiumEntitlement::getExpiresAt).orElse(null));
        return res;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getHistory(Long playerId) {
        return paymentRepository.findByPlayerIdOrderByCreatedAtDesc(playerId).stream()
                .map(tx -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("internalTxId", tx.getInternalTxId());
                    m.put("planCode", tx.getPlanCode());
                    m.put("razorpayOrderId", tx.getRazorpayOrderId());
                    m.put("razorpayPaymentId", tx.getRazorpayPaymentId());
                    m.put("amountInPaise", tx.getAmountInPaise());
                    m.put("currency", tx.getCurrency());
                    m.put("status", tx.getStatus());
                    m.put("createdAt", tx.getCreatedAt());
                    m.put("verifiedAt", tx.getVerifiedAt());
                    return m;
                }).toList();
    }

    private void activateOrExtendEntitlement(Player player, String planCode, PaymentTransaction tx) {
        int durationDays = planConfig.getPlan(planCode).map(PlanDefinition::durationDays).orElse(30);
        LocalDateTime now = LocalDateTime.now();

        Optional<PremiumEntitlement> existing = entitlementRepository
                .findFirstByPlayerIdAndActiveTrueOrderByGrantedAtDesc(player.getId())
                .filter(PremiumEntitlement::isCurrentlyValid);

        LocalDateTime baseStart = existing
                .map(PremiumEntitlement::getExpiresAt)
                .filter(exp -> exp != null && exp.isAfter(now))
                .orElse(now);

        PremiumEntitlement ent = existing.orElseGet(PremiumEntitlement::new);
        ent.setPlayer(player);
        ent.setPlanCode(planCode);
        ent.setPaymentTransaction(tx);
        ent.setActive(true);
        if (ent.getGrantedAt() == null) {
            ent.setGrantedAt(now);
        }
        ent.setExpiresAt(baseStart.plusDays(durationDays));
        entitlementRepository.save(ent);
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public static String hmacSha256(String data, String secret) {
        try {
            Mac sha256 = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            sha256.init(secretKey);
            byte[] hash = sha256.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to compute HMAC-SHA256", e);
        }
    }
}
