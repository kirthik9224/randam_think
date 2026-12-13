package com.randomthinkinggame.service;

import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.entity.PremiumEntitlement;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumEntitlementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SecretNumberDuelServiceTest {

    @Autowired
    private SecretNumberDuelService duelService;

    @Autowired
    private PlayerRepository playerRepository;

    @Autowired
    private PremiumEntitlementRepository entitlementRepository;

    @Autowired
    private GameCoinWalletService walletService;

    private Player p1;
    private Player p2;
    private Player guest;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        p1 = playerRepository.save(new Player("duel_p1_" + suffix, "p1_" + suffix + "@test.com", "pass", "USER"));
        p2 = playerRepository.save(new Player("duel_p2_" + suffix, "p2_" + suffix + "@test.com", "pass", "USER"));
        guest = playerRepository.save(new Player("guest_" + suffix, "g_" + suffix + "@test.com", "pass", "GUEST"));

        PremiumEntitlement e1 = new PremiumEntitlement();
        e1.setPlayer(p1);
        entitlementRepository.save(e1);

        PremiumEntitlement e2 = new PremiumEntitlement();
        e2.setPlayer(p2);
        entitlementRepository.save(e2);

        walletService.adminAdjustBalance(p1.getId(), 500L, "Test seed");
        walletService.adminAdjustBalance(p2.getId(), 500L, "Test seed");
    }

    @Test
    void insufficientCoinsPreventsCreatingDuel() {
        walletService.adminAdjustBalance(p1.getId(), -500L, "Drain for test");
        assertThrows(BadRequestException.class, () ->
                duelService.createMatch(p1.getId(), 1, 100, "MEDIUM"));
    }

    @Test
    void duplicateJoinAndReconnectDoNotChargeTwice() {
        Map<String, Object> created = duelService.createMatch(p1.getId(), 1, 100, "MEDIUM");
        String code = (String) created.get("matchCode");
        assertEquals(450L, walletService.getOrCreateWallet(p1.getId()).getBalance());

        // Cannot join own match
        assertThrows(BadRequestException.class, () -> duelService.joinMatch(code, p1.getId()));
        assertEquals(450L, walletService.getOrCreateWallet(p1.getId()).getBalance());

        // Player 2 joins once -> 450 coins remaining
        duelService.joinMatch(code, p2.getId());
        assertEquals(450L, walletService.getOrCreateWallet(p2.getId()).getBalance());

        // Duplicate join rejected -> no second deduction
        assertThrows(BadRequestException.class, () -> duelService.joinMatch(code, p2.getId()));
        assertEquals(450L, walletService.getOrCreateWallet(p2.getId()).getBalance());

        // Reconnect (getMatchState) does not charge again
        duelService.getMatchState(code);
        assertEquals(450L, walletService.getOrCreateWallet(p1.getId()).getBalance());
        assertEquals(450L, walletService.getOrCreateWallet(p2.getId()).getBalance());
    }

    @Test
    void guestCannotCreatePremiumMatch() {
        assertThrows(BadRequestException.class, () ->
                duelService.createMatch(guest.getId(), 1, 100, "MEDIUM"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void full14RoundDuelAlternatesRolesAndHidesSecretUntilReveal() {
        Map<String, Object> created = duelService.createMatch(p1.getId(), 1, 50, "EASY");
        String code = (String) created.get("matchCode");

        Map<String, Object> joined = duelService.joinMatch(code, p2.getId());
        assertEquals("IN_PROGRESS", joined.get("status"));

        for (int round = 1; round <= 14; round++) {
            Long setterId = (round % 2 == 1) ? p1.getId() : p2.getId();
            Long guesserId = (round % 2 == 1) ? p2.getId() : p1.getId();

            Map<String, Object> locked = duelService.lockSecret(code, setterId, 25);
            List<Map<String, Object>> rounds = (List<Map<String, Object>>) locked.get("rounds");
            Map<String, Object> current = rounds.get(round - 1);

            // Secret must NOT be exposed before round completion
            assertFalse(current.containsKey("revealedSecret"));

            if (round <= 10) {
                // Guesser wins rounds 1..10
                Map<String, Object> afterGuess = duelService.submitGuess(code, guesserId, 25);
                List<Map<String, Object>> updatedRounds = (List<Map<String, Object>>) afterGuess.get("rounds");
                assertEquals(25, updatedRounds.get(round - 1).get("revealedSecret"));
            } else {
                // Guesser exhausts 5 chances in EASY mode -> 0 points
                for (int c = 1; c <= 5; c++) {
                    duelService.submitGuess(code, guesserId, 10 + c);
                }
            }
        }

        Map<String, Object> finalState = duelService.getMatchState(code);
        assertEquals("COMPLETED", finalState.get("status"));
        assertEquals(5, finalState.get("player1Score"));
        assertEquals(5, finalState.get("player2Score"));
        assertTrue((Boolean) finalState.get("draw"));
        assertNull(finalState.get("winnerId"));
    }
}
