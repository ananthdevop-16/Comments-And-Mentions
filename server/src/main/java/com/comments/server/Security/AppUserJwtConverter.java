package com.comments.server.Security;

import com.comments.server.Entity.AppUser;
import com.comments.server.Repository.AppUserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.core.convert.converter.Converter;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AppUserJwtConverter
        implements Converter<Jwt, AbstractAuthenticationToken> { //Our converter transforms a validated JWT into an authentication object that Spring Security understands.

    private final AppUserRepository appUserRepository;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {

        Long userId;

        try {

            userId = Long.parseLong(jwt.getSubject());

        } catch (NumberFormatException ex) {

            throw new InvalidBearerTokenException(
                    "Invalid user ID in token"
            );
        }

        if (userId <= 0) {

            throw new InvalidBearerTokenException(
                    "Invalid user ID in token"
            );
        }

        AppUser user = appUserRepository
                .findById(userId)
                .orElseThrow(() ->
                        new InvalidBearerTokenException(
                                "User does not exist"
                        )
                );

        //Convert the database role into an authority..Spring Security represents permissions using GrantedAuthority.
        List<GrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority(
                        "ROLE_" + user.getRole().name()
                )
        );

        return new JwtAuthenticationToken(
                jwt,
                authorities,
                user.getId().toString()
        );
    }
}