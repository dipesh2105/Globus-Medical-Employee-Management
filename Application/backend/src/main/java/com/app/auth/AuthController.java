package com.app.auth;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.common.error.ApiError;
import com.app.common.error.ApiErrorResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        org.springframework.security.core.Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException exception) {
            // Bad password, unknown user and disabled account all get the same answer,
            // so the response never reveals which accounts exist or are disabled.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiErrorResponse(new ApiError(
                            "INVALID_CREDENTIALS", "Username or password is incorrect", null)));
        }
        return ResponseEntity.ok(tokenFor(authentication));
    }

    /**
     * Issues a fresh token for a caller that still holds a valid one (sliding session).
     * The JWT filter has already verified the token and reloaded the user from the database,
     * so a disabled account or changed role is picked up here.
     */
    @PostMapping("/refresh")
    public LoginResponse refresh(org.springframework.security.core.Authentication authentication) {
        return tokenFor(authentication);
    }

    private LoginResponse tokenFor(org.springframework.security.core.Authentication authentication) {
        org.springframework.security.core.userdetails.UserDetails user =
                (org.springframework.security.core.userdetails.UserDetails) authentication.getPrincipal();
        String role = user.getAuthorities().stream()
                .findFirst().map(authority -> authority.getAuthority().replace("ROLE_", ""))
                .orElse("USER");
        return jwtService.issueToken(user.getUsername(), role);
    }
}
