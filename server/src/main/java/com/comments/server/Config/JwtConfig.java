package com.comments.server.Config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import org.springframework.security.converter.RsaKeyConverters;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;

import java.io.IOException;
import java.io.InputStream;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    @Bean
    public JwtDecoder jwtDecoder(
            JwtProperties jwtProperties
    ) throws IOException {

        RSAPublicKey publicKey;

        //Load the RSA public key
        try (InputStream inputStream =
                     jwtProperties.getPublicKey().getInputStream()) {

            publicKey = RsaKeyConverters.x509()
                    .convert(inputStream);
        }

        //It performs token parsing and cryptographic signature verification.
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder
                        .withPublicKey(publicKey)
                        .signatureAlgorithm(SignatureAlgorithm.RS256)
                        .build();

        JwtTimestampValidator timestampValidator =
                new JwtTimestampValidator(Duration.ZERO);

        JwtIssuerValidator issuerValidator =
                new JwtIssuerValidator(
                        jwtProperties.getIssuer()
                );

        OAuth2TokenValidator<Jwt> validator =
                new DelegatingOAuth2TokenValidator<>(
                        timestampValidator,
                        issuerValidator,
                        jwt -> validateRequiredClaims(jwt, jwtProperties.getExpirationSeconds())
                );

        decoder.setJwtValidator(validator);

        return decoder;
    }


    private OAuth2TokenValidatorResult validateRequiredClaims(
            Jwt jwt, long maxLifetimeSeconds
    ) {

        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();

        if (issuedAt == null) {
            return invalidToken("Missing issued-at claim");
        }

        if (expiresAt == null) {
            return invalidToken("Missing expiration claim");
        }

        if (issuedAt.isAfter(Instant.now())) {
            return invalidToken("Token issued in the future");
        }

        if (!expiresAt.isAfter(issuedAt)) {
            return invalidToken("Invalid token expiration");
        }

        if (Duration.between(issuedAt, expiresAt).compareTo(Duration.ofSeconds(maxLifetimeSeconds)) > 0) {
            return invalidToken("Token lifetime exceeds configured maximum");
        }

        String subject = jwt.getSubject();

        if (subject == null || subject.isBlank()) {
            return invalidToken("Missing subject claim");
        }

        try {

            long userId = Long.parseLong(subject);

            if (userId <= 0) {
                return invalidToken("Invalid user ID");
            }

        } catch (NumberFormatException ex) {

            return invalidToken("Invalid user ID");
        }

        return OAuth2TokenValidatorResult.success();
    }


    private OAuth2TokenValidatorResult invalidToken(
            String message
    ) {

        OAuth2Error error = new OAuth2Error(
                "invalid_token",
                message,
                null
        );

        return OAuth2TokenValidatorResult.failure(error);
    }
}
