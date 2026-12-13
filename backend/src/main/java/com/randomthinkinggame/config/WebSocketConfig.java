package com.randomthinkinggame.config;

import com.randomthinkinggame.entity.PremiumMatch;
import com.randomthinkinggame.repository.PremiumMatchRepository;
import com.randomthinkinggame.security.JwtService;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtService jwtService;
    private final PremiumMatchRepository matchRepository;
    private final String allowedOrigins;
    private final Environment environment;

    public WebSocketConfig(
            JwtService jwtService,
            PremiumMatchRepository matchRepository,
            @Value("${cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}") String allowedOrigins,
            Environment environment) {
        this.jwtService = jwtService;
        this.matchRepository = matchRepository;
        this.allowedOrigins = allowedOrigins;
        this.environment = environment;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origins = CorsConfig.parseAndValidateOrigins(allowedOrigins, environment.acceptsProfiles(Profiles.of("prod")));
        registry.addEndpoint("/ws-multiplayer", "/ws")
                .setAllowedOrigins(origins)
                .withSockJS();

        registry.addEndpoint("/ws-multiplayer", "/ws")
                .setAllowedOrigins(origins);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) return message;

                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String authHeader = accessor.getFirstNativeHeader("Authorization");
                    if (authHeader != null && authHeader.startsWith("Bearer ")) {
                        String token = authHeader.substring(7);
                        Claims claims = jwtService.parseAndValidate(token);
                        String playerId = claims.getSubject();
                        String role = claims.get("role", String.class);
                        accessor.setUser(new UsernamePasswordAuthenticationToken(
                                playerId,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + (role != null ? role : "PLAYER")))
                        ));
                    }
                } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    String dest = accessor.getDestination();
                    if (dest != null && dest.startsWith("/topic/duel/")) {
                        if (accessor.getUser() == null) {
                            throw new IllegalStateException("Authentication required to subscribe to duel topics.");
                        }
                        Long playerId = Long.valueOf(accessor.getUser().getName());
                        String matchCode = dest.substring("/topic/duel/".length());
                        PremiumMatch match = matchRepository.findByMatchCode(matchCode)
                                .orElseThrow(() -> new IllegalStateException("Match not found"));
                        boolean isP1 = match.getPlayer1().getId().equals(playerId);
                        boolean isP2 = match.getPlayer2() != null && match.getPlayer2().getId().equals(playerId);
                        if (!isP1 && !isP2) {
                            throw new IllegalStateException("Unauthorized: not a participant in this duel.");
                        }
                    }
                }
                return message;
            }
        });
    }
}
