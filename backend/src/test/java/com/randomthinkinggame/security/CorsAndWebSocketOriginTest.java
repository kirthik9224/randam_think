package com.randomthinkinggame.security;

import com.randomthinkinggame.config.CorsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsAndWebSocketOriginTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void permittedOriginReceivesCredentialedCorsHeadersAndDisallowedOriginIsRejected() throws Exception {
        mockMvc.perform(options("/api/coin-wallet/packages")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(options("/api/coin-wallet/packages")
                        .header("Origin", "https://evil.example.com")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void sockJsEndpointAllowsPermittedOriginAndRejectsUnapprovedOrigin() {
        HttpHeaders allowedHeaders = new HttpHeaders();
        allowedHeaders.setOrigin("http://localhost:5173");
        ResponseEntity<String> allowedRes = restTemplate.exchange(
                "http://localhost:" + port + "/ws-multiplayer/info",
                HttpMethod.GET,
                new HttpEntity<>(allowedHeaders),
                String.class);
        assertEquals(HttpStatus.OK, allowedRes.getStatusCode());

        HttpHeaders rejectedHeaders = new HttpHeaders();
        rejectedHeaders.setOrigin("https://evil.example.com");
        ResponseEntity<String> rejectedRes = restTemplate.exchange(
                "http://localhost:" + port + "/ws-multiplayer/info",
                HttpMethod.GET,
                new HttpEntity<>(rejectedHeaders),
                String.class);
        assertEquals(HttpStatus.FORBIDDEN, rejectedRes.getStatusCode());
    }

    @Test
    void nativeWebSocketAllowsPermittedOriginAndRejectsUnapprovedOrigin() throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();

        WebSocketHttpHeaders allowedHeaders = new WebSocketHttpHeaders();
        allowedHeaders.setOrigin("http://localhost:5173");
        WebSocketSession session = client.execute(
                new TextWebSocketHandler(),
                allowedHeaders,
                URI.create("ws://localhost:" + port + "/ws-multiplayer")
        ).get(5, TimeUnit.SECONDS);
        assertTrue(session.isOpen());
        session.close();

        WebSocketHttpHeaders rejectedHeaders = new WebSocketHttpHeaders();
        rejectedHeaders.setOrigin("https://evil.example.com");
        assertThrows(Exception.class, () -> client.execute(
                new TextWebSocketHandler(),
                rejectedHeaders,
                URI.create("ws://localhost:" + port + "/ws-multiplayer")
        ).get(5, TimeUnit.SECONDS));
    }

    @Test
    void corsOriginParserHandlesMultipleTrimmedOriginsAndRejectsEmptyOrWildcardInProd() {
        assertArrayEquals(
                new String[]{"https://app.example.com", "https://admin.example.com"},
                CorsConfig.parseAndValidateOrigins(" https://app.example.com , https://admin.example.com ", true));

        assertThrows(IllegalStateException.class, () -> CorsConfig.parseAndValidateOrigins("", true));
        assertThrows(IllegalStateException.class, () -> CorsConfig.parseAndValidateOrigins(null, true));
        assertThrows(IllegalStateException.class, () -> CorsConfig.parseAndValidateOrigins("*", true));
        assertThrows(IllegalStateException.class, () -> CorsConfig.parseAndValidateOrigins("https://app.example.com,*", true));
    }
}
