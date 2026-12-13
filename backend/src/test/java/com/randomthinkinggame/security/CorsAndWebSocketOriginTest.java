package com.randomthinkinggame.security;

import com.randomthinkinggame.config.CorsConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsAndWebSocketOriginTest {

    @Autowired
    private MockMvc mockMvc;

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
    void wildcardOriginIsRejectedInProduction() {
        assertThrows(IllegalStateException.class,
                () -> CorsConfig.parseAndValidateOrigins("*", true));
        assertThrows(IllegalStateException.class,
                () -> CorsConfig.parseAndValidateOrigins("https://app.example.com,*", true));
        assertArrayEquals(new String[]{"https://app.example.com"},
                CorsConfig.parseAndValidateOrigins("https://app.example.com", true));
    }
}
