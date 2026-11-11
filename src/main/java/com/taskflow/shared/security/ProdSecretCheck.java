package com.taskflow.shared.security;

import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Stops the application from starting in production with a JWT secret that is empty, the
 * development placeholder from application.yml, or too short for HS256 (32 bytes).
 * The check runs when the bean is created, so a bad secret fails startup instead of
 * silently signing tokens with a publicly known key.
 */
@Component
@Profile("prod")
public class ProdSecretCheck {

    static final String PLACEHOLDER =
            "change-this-to-a-real-256-bit-secret-before-prod-change-this-too";

    static final int MIN_BYTES = 32;

    public ProdSecretCheck(@Value("${taskflow.jwt.secret}") String secret) {
        verify(secret);
    }

    static void verify(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET is empty; refusing to start with the prod profile");
        }
        if (PLACEHOLDER.equals(secret)) {
            throw new IllegalStateException(
                    "JWT_SECRET is the development placeholder; set a real secret before using the prod profile");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET is shorter than " + MIN_BYTES + " bytes; refusing to start with the prod profile");
        }
    }
}
