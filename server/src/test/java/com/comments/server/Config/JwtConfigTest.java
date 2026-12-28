package com.comments.server.Config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.security.oauth2.jwt.JwtValidationException;

import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtConfigTest {
    @Test
    void enforcesConfiguredLifetimeFromIssuance() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var keys = generator.generateKeyPair();
        String pem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder().encodeToString(keys.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----";
        var properties = new JwtProperties();
        properties.setPublicKey(new ByteArrayResource(pem.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        properties.setIssuer("test");
        properties.setExpirationSeconds(120);
        var decoder = new JwtConfig().jwtDecoder(properties);
        var signer = new RSASSASigner(keys.getPrivate());
        Instant issued = Instant.now().minusSeconds(30);

        assertEquals("1", decoder.decode(sign(signer, issued, 120)).getSubject());
        String overLimit = sign(signer, issued, 121);
        assertThrows(JwtValidationException.class, () -> decoder.decode(overLimit));
    }

    private String sign(RSASSASigner signer, Instant issued, long lifetime) throws Exception {
        var claims = new JWTClaimsSet.Builder()
                .issuer("test").subject("1")
                .issueTime(Date.from(issued))
                .expirationTime(Date.from(issued.plusSeconds(lifetime)))
                .build();
        var token = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        token.sign(signer);
        return token.serialize();
    }
}
