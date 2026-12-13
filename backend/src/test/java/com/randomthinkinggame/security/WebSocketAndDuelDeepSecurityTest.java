package com.randomthinkinggame.security;

import com.randomthinkinggame.config.WebSocketConfig;
import com.randomthinkinggame.entity.Player;
import com.randomthinkinggame.entity.PremiumEntitlement;
import com.randomthinkinggame.exception.BadRequestException;
import com.randomthinkinggame.repository.PlayerRepository;
import com.randomthinkinggame.repository.PremiumEntitlementRepository;
import com.randomthinkinggame.service.GameCoinWalletService;
import com.randomthinkinggame.service.SecretNumberDuelService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.ExecutorSubscribableChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class WebSocketAndDuelDeepSecurityTest {

    @Autowired private WebSocketConfig webSocketConfig;
    @Autowired private com.randomthinkinggame.controller.MultiplayerWsController wsController;
    @Autowired private JwtService jwtService;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private PremiumEntitlementRepository entitlementRepository;
    @Autowired private GameCoinWalletService walletService;
    @Autowired private SecretNumberDuelService duelService;

    private Player userA, userB, userC;
    private List<ChannelInterceptor> interceptors;

    @BeforeEach
    void setUp() {
        userA = createEligible("wsA");
        userB = createEligible("wsB");
        userC = createEligible("wsC");

        interceptors = new ArrayList<>();
        webSocketConfig.configureClientInboundChannel(new ChannelRegistration() {
            @Override
            public ChannelRegistration interceptors(ChannelInterceptor... list) {
                interceptors.addAll(List.of(list));
                return this;
            }
        });
    }

    private Player createEligible(String prefix) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        Player p = playerRepository.save(new Player(prefix + "_" + s, prefix + "_" + s + "@test.com", "pass", "PLAYER"));
        PremiumEntitlement ent = new PremiumEntitlement();
        ent.setPlayer(p);
        entitlementRepository.save(ent);
        walletService.adminAdjustBalance(p.getId(), 500L, "Seed");
        return p;
    }

    @Test
    void stompConnectValidatesJwtAndRejectsInvalidJwt() {
        String tokenA = jwtService.generateToken(userA.getId(), userA.getUsername(), "PLAYER");
        StompHeaderAccessor validAcc = StompHeaderAccessor.create(StompCommand.CONNECT);
        validAcc.setNativeHeader("Authorization", "Bearer " + tokenA);
        validAcc.setLeaveMutable(true);
        Message<byte[]> validMsg = MessageBuilder.createMessage(new byte[0], validAcc.getMessageHeaders());

        ExecutorSubscribableChannel ch = new ExecutorSubscribableChannel();
        interceptors.get(0).preSend(validMsg, ch);
        assertEquals(String.valueOf(userA.getId()), validAcc.getUser().getName());

        StompHeaderAccessor badAcc = StompHeaderAccessor.create(StompCommand.CONNECT);
        badAcc.setNativeHeader("Authorization", "Bearer invalid.token.here");
        badAcc.setLeaveMutable(true);
        Message<byte[]> badMsg = MessageBuilder.createMessage(new byte[0], badAcc.getMessageHeaders());
        assertThrows(Exception.class, () -> interceptors.get(0).preSend(badMsg, ch));
    }

    @Test
    void stompSubscribeAndDuelOperationsEnforceMatchMembership() {
        Map<String, Object> created = duelService.createMatch(userA.getId(), 1, 100, "MEDIUM");
        String code = (String) created.get("matchCode");
        duelService.joinMatch(code, userB.getId());

        ExecutorSubscribableChannel ch = new ExecutorSubscribableChannel();

        // Participant A can subscribe
        StompHeaderAccessor subA = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subA.setDestination("/topic/duel/" + code);
        subA.setUser(new UsernamePasswordAuthenticationToken(String.valueOf(userA.getId()), null));
        assertDoesNotThrow(() -> interceptors.get(0).preSend(MessageBuilder.createMessage(new byte[0], subA.getMessageHeaders()), ch));

        // Unrelated User C is rejected from subscribing
        StompHeaderAccessor subC = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subC.setDestination("/topic/duel/" + code);
        subC.setUser(new UsernamePasswordAuthenticationToken(String.valueOf(userC.getId()), null));
        assertThrows(IllegalStateException.class, () ->
                interceptors.get(0).preSend(MessageBuilder.createMessage(new byte[0], subC.getMessageHeaders()), ch));

        // Unrelated User C cannot lock secret or submit guess
        assertThrows(BadRequestException.class, () -> duelService.lockSecret(code, userC.getId(), 42));
        duelService.lockSecret(code, userA.getId(), 42);
        assertThrows(BadRequestException.class, () -> duelService.submitGuess(code, userC.getId(), 42));
    }

    @Test
    void stompSendWithoutAuthenticatedPrincipalIsRejected() {
        assertThrows(IllegalStateException.class, () ->
                wsController.submitGuess("ROOM1", Map.of("guess", 50, "playerId", userB.getId()), null));
        assertThrows(IllegalStateException.class, () ->
                wsController.toggleReady("ROOM1", null));
    }
}
