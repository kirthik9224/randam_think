package com.randomthinkinggame.config;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Component
public class PremiumPlanConfig {

    public record PlanDefinition(String planCode, String name, int durationDays, long amountInPaise, String currency, String description) {}

    private static final Map<String, PlanDefinition> PLANS = new LinkedHashMap<>();

    static {
        PLANS.put("MONTHLY", new PlanDefinition("MONTHLY", "Monthly Pass", 30, 9900L, "INR", "30 days of Premium Arena & Secret Number Duel"));
        PLANS.put("QUARTERLY", new PlanDefinition("QUARTERLY", "Quarterly Pass", 90, 24900L, "INR", "90 days of Premium Arena & Secret Number Duel"));
        PLANS.put("YEARLY", new PlanDefinition("YEARLY", "Yearly Pass", 365, 79900L, "INR", "365 days of Premium Arena & Secret Number Duel"));
    }

    public Optional<PlanDefinition> getPlan(String planCode) {
        if (planCode == null) return Optional.empty();
        return Optional.ofNullable(PLANS.get(planCode.trim().toUpperCase()));
    }

    public List<PlanDefinition> getAllPlans() {
        return List.copyOf(PLANS.values());
    }
}
