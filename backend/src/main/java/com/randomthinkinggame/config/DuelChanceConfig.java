package com.randomthinkinggame.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class DuelChanceConfig {

    @Value("${duel.chances.easy:5}")
    private int easyChances;

    @Value("${duel.chances.medium:7}")
    private int mediumChances;

    @Value("${duel.chances.hard:9}")
    private int hardChances;

    @Value("${duel.chances.expert:11}")
    private int expertChances;

    @Value("${duel.entry.coin-cost:50}")
    private long duelEntryCoinCost;

    public long getDuelEntryCoinCost() {
        return duelEntryCoinCost;
    }

    public int getChancesForDifficulty(String difficulty) {
        if (difficulty == null) return mediumChances;
        return switch (difficulty.toUpperCase()) {
            case "EASY" -> easyChances;
            case "HARD" -> hardChances;
            case "EXPERT" -> expertChances;
            default -> mediumChances;
        };
    }
}
