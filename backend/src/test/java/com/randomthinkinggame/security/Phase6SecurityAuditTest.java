package com.randomthinkinggame.security;

import com.randomthinkinggame.config.WebSocketConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Phase6SecurityAuditTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WebSocketConfig webSocketConfig;

    @Test
    void unauthenticatedMultiplayerAndAdminEndpointsAreRejected() throws Exception {
        mockMvc.perform(get("/api/multiplayer/rooms")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/duel/open")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/wallet/balances")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/coin-wallet/refund")).andExpect(status().isUnauthorized());
    }

    @Test
    void stompSubscribeToPrivateDuelTopicWithoutAuthIsRejected() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/duel/DUEL-123456");
        accessor.setLeaveMutable(true);
        Message<byte[]> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        org.springframework.messaging.support.ExecutorSubscribableChannel channel =
                new org.springframework.messaging.support.ExecutorSubscribableChannel();
        webSocketConfig.configureClientInboundChannel(
                new org.springframework.messaging.simp.config.ChannelRegistration() {
                    @Override
                    public org.springframework.messaging.simp.config.ChannelRegistration interceptors(
                            org.springframework.messaging.support.ChannelInterceptor... interceptors) {
                        for (var i : interceptors) {
                            assertThrows(IllegalStateException.class, () -> i.preSend(msg, channel));
                        }
                        return this;
                    }
                });
    }
}
