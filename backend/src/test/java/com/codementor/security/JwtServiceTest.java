package com.codementor.security;

import com.codementor.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private AppProperties propsWithSecret(String base64Secret, long accessExpiryMs) {
        return new AppProperties(
                "http://localhost:5173",
                new AppProperties.Jwt(base64Secret, accessExpiryMs, 604800000L),
                new AppProperties.Cookie("cm_refresh_token", "/api/auth", false, "Lax"),
                new AppProperties.RateLimit(10, 60, 30, 60),
                new AppProperties.Ai("", "https://api.openai.com/v1", "gpt-4o-mini", 5000, 5000, 2000, 12, 12000)
        );
    }

    private String strongSecret() {
        byte[] bytes = new byte[48];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (i + 17);
        }
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void generatesAndValidatesAccessToken() {
        JwtService jwtService = new JwtService(propsWithSecret(strongSecret(), 60_000L));
        AuthenticatedUser user = new AuthenticatedUser(42L, "alice", "alice@example.com", "hash");

        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.validateAndExtractUserId(token)).contains(42L);
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = new JwtService(propsWithSecret(strongSecret(), -1000L));
        AuthenticatedUser user = new AuthenticatedUser(7L, "bob", "bob@example.com", "hash");

        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.validateAndExtractUserId(token)).isEmpty();
    }

    @Test
    void rejectsTokenSignedWithDifferentKey() {
        JwtService issuer = new JwtService(propsWithSecret(strongSecret(), 60_000L));
        byte[] other = new byte[48];
        for (int i = 0; i < other.length; i++) {
            other[i] = (byte) (200 - i);
        }
        JwtService verifier = new JwtService(propsWithSecret(Base64.getEncoder().encodeToString(other), 60_000L));

        String token = issuer.generateAccessToken(new AuthenticatedUser(1L, "a", "a@b.com", "h"));

        assertThat(verifier.validateAndExtractUserId(token)).isEmpty();
    }

    @Test
    void rejectsShortSecretAtStartup() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());
        assertThatThrownBy(() -> new JwtService(propsWithSecret(shortSecret, 60_000L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }
}
