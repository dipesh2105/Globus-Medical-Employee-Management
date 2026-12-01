package com.app.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

class AuthControllerTest {
    private final AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    private final AuthController controller =
            new AuthController(authenticationManager, new JwtService("local-development-secret-change-me", 60_000));

    @Test
    void wrongPasswordIsUnauthorized() {
        assertThat(loginFailingWith(new BadCredentialsException("bad"))).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void disabledAccountIsUnauthorizedNotServerError() {
        assertThat(loginFailingWith(new DisabledException("disabled"))).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @SuppressWarnings("null")
    private HttpStatus loginFailingWith(AuthenticationException exception) {
        when(authenticationManager.authenticate(any(Authentication.class))).thenThrow(exception);
        return HttpStatus.valueOf(controller.login(new LoginRequest("j.doe", "password123")).getStatusCode().value());
    }
}
