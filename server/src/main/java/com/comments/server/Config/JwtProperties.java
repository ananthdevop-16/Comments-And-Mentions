package com.comments.server.Config;

import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    private String issuer;

    @Positive
    private long expirationSeconds;

    private Resource publicKey;

    private Resource privateKey;


}
