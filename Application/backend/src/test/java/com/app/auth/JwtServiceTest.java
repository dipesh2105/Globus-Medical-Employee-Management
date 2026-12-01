package com.app.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtServiceTest {
    private static final String VALID_SECRET = "local-development-secret-change-me";

    @Test
    void issuesTokenForExpectedUserWithExpiration() {
        JwtService jwtService = new JwtService(VALID_SECRET, 60_000);

        LoginResponse response = jwtService.issueToken("av.chen");

        assertThat(jwtService.extractUsername(response.token())).isEqualTo("av.chen");
        assertThat(jwtService.isValid(response.token(), "av.chen")).isTrue();
        assertThat(response.expiresAt()).isAfter(java.time.Instant.now());
    }

    @Test
    void rejectsSecretShorterThanThirtyTwoBytes() {
        assertThatThrownBy(() -> new JwtService("too-short", 60_000))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("32");
    }
}
