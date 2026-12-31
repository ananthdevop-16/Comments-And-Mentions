package com.comments.server.Security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CurrentUserTest {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getUserIdAndRoles_authenticatedJwt_returnsExpectedValues() {
        Jwt jwt = new Jwt("tok", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"), Map.of("sub", "42"));
        JwtAuthenticationToken auth = new JwtAuthenticationToken(
                jwt, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), "42");
        SecurityContextHolder.getContext().setAuthentication(auth);

        assertThat(currentUser.getUserId()).isEqualTo(42L);
        assertThat(currentUser.isAdmin()).isTrue();
        assertThat(currentUser.hasRole("USER")).isFalse();
    }

    @Test
    void getUserId_noAuthentication_throwsAuthenticationCredentialsNotFound() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(currentUser::getUserId)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }

    @Test
    void getUserId_nonJwtAuthentication_throwsAuthenticationCredentialsNotFound() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user", "pass"));

        assertThatThrownBy(currentUser::getUserId)
                .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
