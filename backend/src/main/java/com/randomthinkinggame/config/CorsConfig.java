package com.randomthinkinggame.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String allowedOrigins;
    private final Environment environment;

    public CorsConfig(
            @Value("${cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}") String allowedOrigins,
            Environment environment) {
        this.allowedOrigins = allowedOrigins;
        this.environment = environment;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = parseAndValidateOrigins(allowedOrigins, environment.acceptsProfiles(Profiles.of("prod")));
        registry.addMapping("/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }

    public static String[] parseAndValidateOrigins(String rawOrigins, boolean isProd) {
        String[] origins = Arrays.stream((rawOrigins == null ? "" : rawOrigins).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
        if (isProd && (origins.length == 0 || Arrays.stream(origins).anyMatch(o -> o.contains("*")))) {
            throw new IllegalStateException("CORS_ALLOWED_ORIGINS must specify explicit non-wildcard origins in production.");
        }
        return origins;
    }
}
