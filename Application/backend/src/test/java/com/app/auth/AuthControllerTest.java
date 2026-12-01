package com.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;

class AuthControllerTest {
    @Test
    void wrongPasswordIsUnauthorized() {
        assertThat(loginFailingWith(new BadCredentialsException("bad"))).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void disabledAccountIsUnauthorizedNotServerError() {
        assertThat(loginFailingWith(new DisabledException("disabled"))).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static HttpStatus loginFailingWith(AuthenticationException exception) {
        AuthenticationManager failingManager = authentication -> {
            throw exception;
        };
        AuthController controller =
                new AuthController(failingManager, new JwtService("local-development-secret-change-me", 60_000));
        return HttpStatus.valueOf(controller.login(new LoginRequest("j.doe", "password123")).getStatusCode().value());
    }
}
