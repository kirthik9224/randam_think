package com.randomthinkinggame.service;

import com.randomthinkinggame.config.DuelChanceConfig;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.entity.PremiumMatch;
import com.randomthinkinggame.entity.SecretNumberGuess;
import com.randomthinkinggame.entity.SecretNumberRound;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.exception.ResourceNotFoundException;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumEntitlementRepository;
import com.randomthinkinggame.repository.PremiumMatchRepository;
import com.randomthinkinggame.repository.SecretNumberGuessRepository;
import com.randomthinkinggame.repository.SecretNumberRoundRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class SecretNumberDuelService {

    private final PremiumMatchRepository matchRepository;
    private final SecretNumberRoundRepository roundRepository;
    private final SecretNumberGuessRepository guessRepository;
    private final PlayerRepository playerRepository;
    private final PremiumEntitlementRepository entitlementRepository;
    private final DuelChanceConfig chanceConfig;
    private final SimpMessagingTemplate messagingTemplate;
    private final GameCoinWalletService walletService;

    public SecretNumberDuelService(
            PremiumMatchRepository matchRepository,
            SecretNumberRoundRepository roundRepository,
            SecretNumberGuessRepository guessRepository,
            PlayerRepository playerRepository,
            PremiumEntitlementRepository entitlementRepository,
            DuelChanceConfig chanceConfig,
            SimpMessagingTemplate messagingTemplate,
            GameCoinWalletService walletService) {
        this.matchRepository = matchRepository;
        this.roundRepository = roundRepository;
        this.guessRepository = guessRepository;
        this.playerRepository = playerRepository;
        this.entitlementRepository = entitlementRepository;
        this.chanceConfig = chanceConfig;
        this.messagingTemplate = messagingTemplate;
        this.walletService = walletService;
    }

    public long getDuelEntryCoinCost() {
        return chanceConfig.getDuelEntryCoinCost();
    }

    private Player requireEligiblePlayer(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new ResourceNotFoundException("Player not found"));
        if ("GUEST".equalsIgnoreCase(player.getRole())) {
            throw new BadRequestException("Guests cannot access Premium Secret Number Duel. Please register or login.");
        }
        boolean hasValidEntitlement = entitlementRepository
                .findFirstByPlayerIdAndActiveTrueOrderByGrantedAtDesc(playerId)
                .map(com.randomthinkinggame.entity.PremiumEntitlement::isCurrentlyValid)
                .orElse(false);
        if (!hasValidEntitlement) {
            throw new BadRequestException("Active Premium Arena entitlement required.");
        }
        return player;
    }

    @Transactional
    public Map<String, Object> createMatch(Long player1Id, int minNumber, int maxNumber, String difficulty) {
        Player player1 = requireEligiblePlayer(player1Id);
        if (minNumber >= maxNumber) {
            throw new BadRequestException("Minimum number must be smaller than maximum number.");
        }

        PremiumMatch match = new PremiumMatch();
        match.setMatchCode("DUEL-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        match.setPlayer1(player1);
        match.setMinNumber(minNumber);
        match.setMaxNumber(maxNumber);
        match.setDifficulty(difficulty != null ? difficulty.toUpperCase() : "MEDIUM");
        match.setChancesPerRound(chanceConfig.getChancesForDifficulty(match.getDifficulty()));
        match.setTotalRounds(14);
        match.setCurrentRound(1);
        match.setStatus("WAITING");

        PremiumMatch saved = matchRepository.save(match);
        long entryCost = chanceConfig.getDuelEntryCoinCost();
        if (entryCost > 0) {
            walletService.spendCoins(player1Id, entryCost, saved.getMatchCode(), "Secret Number Duel entry");
        }
        return toSafeMatchDTO(saved);
    }

    @Transactional
    public Map<String, Object> joinMatch(String matchCode, Long player2Id) {
        Player player2 = requireEligiblePlayer(player2Id);
        PremiumMatch match = matchRepository.findByMatchCode(matchCode)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchCode));

        if (!"WAITING".equals(match.getStatus())) {
            throw new BadRequestException("Match is not open for joining.");
        }
        if (match.getPlayer1().getId().equals(player2Id)) {
            throw new BadRequestException("Cannot join your own match.");
        }

        match.setPlayer2(player2);
        match.setStatus("IN_PROGRESS");
        matchRepository.save(match);

        long entryCost = chanceConfig.getDuelEntryCoinCost();
        if (entryCost > 0) {
            walletService.spendCoins(player2Id, entryCost, match.getMatchCode(), "Secret Number Duel entry");
        }

        // Initialize Round 1: Player 1 sets secret, Player 2 guesses
        SecretNumberRound round1 = new SecretNumberRound();
        round1.setMatch(match);
        round1.setRoundNumber(1);
        round1.setSetter(match.getPlayer1());
        round1.setGuesser(player2);
        round1.setChancesAllowed(match.getChancesPerRound());
        round1.setStatus("AWAITING_SECRET");
        roundRepository.save(round1);

        Map<String, Object> dto = toSafeMatchDTO(match);
        broadcastMatchUpdate(match.getMatchCode(), dto);
        return dto;
    }

    @Transactional
    public Map<String, Object> lockSecret(String matchCode, Long playerId, int secretNumber) {
        PremiumMatch match = matchRepository.findByMatchCode(matchCode)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));
        if (!"IN_PROGRESS".equals(match.getStatus())) {
            throw new BadRequestException("Match is not in progress.");
        }
        if (secretNumber < match.getMinNumber() || secretNumber > match.getMaxNumber()) {
            throw new BadRequestException("Secret number must be between " + match.getMinNumber() + " and " + match.getMaxNumber());
        }

        SecretNumberRound round = roundRepository.findByMatchIdAndRoundNumber(match.getId(), match.getCurrentRound())
                .orElseThrow(() -> new ResourceNotFoundException("Current round not found"));

        if (!round.getSetter().getId().equals(playerId)) {
            throw new BadRequestException("Only the current round's setter can lock the secret number.");
        }
        if (round.isSecretLocked()) {
            throw new BadRequestException("Secret number is already locked and cannot be modified.");
        }

        round.setSecretNumber(secretNumber);
        round.setSecretLocked(true);
        round.setStatus("GUESSING");
        round.setLockedAt(LocalDateTime.now());
        roundRepository.save(round);

        Map<String, Object> dto = toSafeMatchDTO(match);
        broadcastMatchUpdate(matchCode, dto);
        return dto;
    }

    @Transactional
    public Map<String, Object> submitGuess(String matchCode, Long playerId, int guessValue) {
        PremiumMatch match = matchRepository.findByMatchCode(matchCode)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));
        if (!"IN_PROGRESS".equals(match.getStatus())) {
            throw new BadRequestException("Match is not in progress.");
        }
        if (guessValue < match.getMinNumber() || guessValue > match.getMaxNumber()) {
            throw new BadRequestException("Guess must be within configured range.");
        }

        SecretNumberRound round = roundRepository.findByMatchIdAndRoundNumber(match.getId(), match.getCurrentRound())
                .orElseThrow(() -> new ResourceNotFoundException("Current round not found"));

        if (!round.getGuesser().getId().equals(playerId)) {
            throw new BadRequestException("It is not your turn to guess.");
        }
        if (!round.isSecretLocked() || !"GUESSING".equals(round.getStatus())) {
            throw new BadRequestException("Round is not accepting guesses.");
        }
        if (round.getAttemptsUsed() >= round.getChancesAllowed()) {
            throw new BadRequestException("All guessing chances have been exhausted.");
        }

        int attemptNumber = round.getAttemptsUsed() + 1;
        round.setAttemptsUsed(attemptNumber);

        int secret = round.getSecretNumber();
        String hint;
        if (guessValue == secret) {
            hint = "CORRECT";
        } else if (guessValue < secret) {
            hint = "TOO_LOW";
        } else {
            hint = "TOO_HIGH";
        }

        SecretNumberGuess guess = new SecretNumberGuess();
        guess.setRound(round);
        guess.setPlayer(round.getGuesser());
        guess.setGuessValue(guessValue);
        guess.setAttemptNumber(attemptNumber);
        guess.setHint(hint);
        guessRepository.save(guess);

        boolean roundEnded = "CORRECT".equals(hint) || attemptNumber >= round.getChancesAllowed();
        if (roundEnded) {
            round.setStatus("COMPLETED");
            round.setCompletedAt(LocalDateTime.now());
            if ("CORRECT".equals(hint)) {
                round.setGuesserWon(true);
                round.setPointsAwarded(1);
                if (round.getGuesser().getId().equals(match.getPlayer1().getId())) {
                    match.setPlayer1Score(match.getPlayer1Score() + 1);
                } else {
                    match.setPlayer2Score(match.getPlayer2Score() + 1);
                }
            } else {
                round.setGuesserWon(false);
                round.setPointsAwarded(0);
            }

            if (match.getCurrentRound() >= match.getTotalRounds()) {
                match.setStatus("COMPLETED");
                match.setCompletedAt(LocalDateTime.now());
                if (match.getPlayer1Score() > match.getPlayer2Score()) {
                    match.setWinnerId(match.getPlayer1().getId());
                } else if (match.getPlayer2Score() > match.getPlayer1Score()) {
                    match.setWinnerId(match.getPlayer2().getId());
                } else {
                    match.setDraw(true);
                }
            } else {
                int nextRoundNum = match.getCurrentRound() + 1;
                match.setCurrentRound(nextRoundNum);
                SecretNumberRound nextRound = new SecretNumberRound();
                nextRound.setMatch(match);
                nextRound.setRoundNumber(nextRoundNum);
                // Alternate roles
                nextRound.setSetter(round.getGuesser());
                nextRound.setGuesser(round.getSetter());
                nextRound.setChancesAllowed(match.getChancesPerRound());
                nextRound.setStatus("AWAITING_SECRET");
                roundRepository.save(nextRound);
            }
            matchRepository.save(match);
        }

        roundRepository.save(round);
        Map<String, Object> dto = toSafeMatchDTO(match);
        broadcastMatchUpdate(matchCode, dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMatchState(String matchCode) {
        PremiumMatch match = matchRepository.findByMatchCode(matchCode)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found"));
        return toSafeMatchDTO(match);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getPlayerMatches(Long playerId) {
        return matchRepository.findByPlayerId(playerId).stream()
                .map(this::toSafeMatchDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getOpenMatches() {
        return matchRepository.findByStatusOrderByCreatedAtDesc("WAITING").stream()
                .map(this::toSafeMatchDTO)
                .toList();
    }

    private void broadcastMatchUpdate(String matchCode, Map<String, Object> dto) {
        if (messagingTemplate != null) {
            messagingTemplate.convertAndSend("/topic/duel/" + matchCode, dto);
        }
    }

    private Map<String, Object> toSafeMatchDTO(PremiumMatch match) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", match.getId());
        dto.put("matchCode", match.getMatchCode());
        dto.put("player1Id", match.getPlayer1().getId());
        dto.put("player1Username", match.getPlayer1().getUsername());
        dto.put("player2Id", match.getPlayer2() != null ? match.getPlayer2().getId() : null);
        dto.put("player2Username", match.getPlayer2() != null ? match.getPlayer2().getUsername() : null);
        dto.put("minNumber", match.getMinNumber());
        dto.put("maxNumber", match.getMaxNumber());
        dto.put("difficulty", match.getDifficulty());
        dto.put("chancesPerRound", match.getChancesPerRound());
        dto.put("totalRounds", match.getTotalRounds());
        dto.put("currentRound", match.getCurrentRound());
        dto.put("player1Score", match.getPlayer1Score());
        dto.put("player2Score", match.getPlayer2Score());
        dto.put("status", match.getStatus());
        dto.put("winnerId", match.getWinnerId());
        dto.put("draw", match.isDraw());

        List<SecretNumberRound> rounds = roundRepository.findByMatchIdOrderByRoundNumberAsc(match.getId());
        List<Map<String, Object>> roundDTOs = new ArrayList<>();
        for (SecretNumberRound r : rounds) {
            Map<String, Object> rDto = new LinkedHashMap<>();
            rDto.put("roundNumber", r.getRoundNumber());
            rDto.put("setterId", r.getSetter().getId());
            rDto.put("setterUsername", r.getSetter().getUsername());
            rDto.put("guesserId", r.getGuesser().getId());
            rDto.put("guesserUsername", r.getGuesser().getUsername());
            rDto.put("secretLocked", r.isSecretLocked());
            rDto.put("chancesAllowed", r.getChancesAllowed());
            rDto.put("attemptsUsed", r.getAttemptsUsed());
            rDto.put("guesserWon", r.isGuesserWon());
            rDto.put("pointsAwarded", r.getPointsAwarded());
            rDto.put("status", r.getStatus());
            // CRITICAL SECURITY: Only reveal secretNumber after round is COMPLETED
            if ("COMPLETED".equals(r.getStatus())) {
                rDto.put("revealedSecret", r.getSecretNumber());
            }
            List<Map<String, Object>> guesses = guessRepository.findByRoundIdOrderByAttemptNumberAsc(r.getId())
                    .stream()
                    .map(g -> {
                        Map<String, Object> gDto = new LinkedHashMap<>();
                        gDto.put("attemptNumber", g.getAttemptNumber());
                        gDto.put("guessValue", g.getGuessValue());
                        gDto.put("hint", g.getHint());
                        return gDto;
                    }).toList();
            rDto.put("guesses", guesses);
            roundDTOs.add(rDto);
        }
        dto.put("rounds", roundDTOs);
        return dto;
    }
}
