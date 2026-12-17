package com.ekoome.security.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("ekoome.auth")
public record JwtProperties(String issuer, String audience, String privateKey, String publicKey,
                            Duration accessLifetime, Duration refreshLifetime) {

    public JwtProperties {
        if (issuer == null || issuer.isBlank() || audience == null || audience.isBlank()
                || privateKey == null || privateKey.isBlank() || publicKey == null || publicKey.isBlank()) {
            throw new IllegalArgumentException("JWT issuer, audience, and signing key locations are required");
        }
        if (accessLifetime == null || accessLifetime.toSeconds() < 1
                || accessLifetime.compareTo(Duration.ofMinutes(15)) > 0
                || refreshLifetime == null || refreshLifetime.compareTo(accessLifetime) < 0
                || refreshLifetime.compareTo(Duration.ofDays(7)) > 0) {
            throw new IllegalArgumentException("JWT access or refresh lifetime is outside the supported range");
        }
    }
}
