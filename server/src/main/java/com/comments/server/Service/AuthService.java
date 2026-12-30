package com.comments.server.Service;

import com.comments.server.Config.JwtProperties;
import com.comments.server.dto.request.LoginRequest;
import com.comments.server.dto.response.LoginResponse;
import com.comments.server.Entity.AppUser;
import com.comments.server.Repository.AppUserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;

    private final AppUserRepository appUserRepository;

    private final JwtService jwtService;

    private final JwtProperties jwtProperties;

    public LoginResponse login(LoginRequest request) {

        Authentication authentication =
                authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(
                                request.getUsername(),
                                request.getPassword()
                        )
                );

        AppUser appUser = appUserRepository
                .findByUsername(authentication.getName())
                .orElseThrow(() ->
                        new BadCredentialsException(
                                "Invalid username or password"
                        )
                );

        String accessToken = jwtService.generateToken(
                appUser.getId()
        );

        return LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(jwtProperties.getExpirationSeconds())
                .build();
    }
}