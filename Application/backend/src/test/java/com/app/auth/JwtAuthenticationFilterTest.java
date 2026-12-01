package com.app.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.AuthenticationEntryPoint;

import jakarta.servlet.FilterChain;

class JwtAuthenticationFilterTest {
    private final JwtService jwtService = new JwtService("0123456789abcdef0123456789abcdef", 60_000);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validTokenForDeletedAccountIsRejectedWith401() throws Exception {
        DatabaseUserDetailsService users = mock(DatabaseUserDetailsService.class);
        when(users.loadUserByUsername("gone.user")).thenThrow(new UsernameNotFoundException("User not found"));
        AuthenticationEntryPoint entryPoint = mock(AuthenticationEntryPoint.class);
        FilterChain chain = mock(FilterChain.class);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, users, entryPoint);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/employees");
        request.addHeader("Authorization", "Bearer " + jwtService.issueToken("gone.user", "ADMIN").token());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chain);

        verify(entryPoint).commence(any(), any(), any(AuthenticationException.class));
        verifyNoInteractions(chain);
    }
}
