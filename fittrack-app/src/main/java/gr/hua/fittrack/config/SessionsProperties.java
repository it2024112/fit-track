package gr.hua.fittrack.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

// Οι ρυθμίσεις για την κλήση της Sessions Service
@ConfigurationProperties(prefix = "fittrack.sessions")
public record SessionsProperties(
        String baseUrl,            // π.χ. http://sessions-service:8081/api/v1
        String apiToken,           // Bearer token (από το .env)
        Duration connectTimeout,
        Duration readTimeout,
        int maxAttempts,
        Duration initialBackoff) { }