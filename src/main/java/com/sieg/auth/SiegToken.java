package com.sieg.auth;

import java.time.Instant;
import java.time.Duration;

public class SiegToken {
    
    private final String accessToken;
    private final Instant expiresAt;

    public SiegToken(String accessToken, Instant expiresAt) {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            throw new IllegalArgumentException("AccessToken não pode ser nulo ou vazio.");
        }
        if (expiresAt == null) {
            throw new IllegalArgumentException("ExpiresAt não pode ser nulo.");
        }
        this.accessToken = accessToken;
        this.expiresAt = expiresAt;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    /**
     * Verifica se o token expirou ou se está para expirar dentro de uma margem de tolerância.
     * @param tolerance A margem de tempo (threshold).
     * @return true se o token está expirado ou próximo de expirar.
     */
    public boolean isExpired(Duration tolerance) {
        Instant thresholdTime = Instant.now().plus(tolerance);
        return expiresAt.isBefore(thresholdTime);
    }
}
