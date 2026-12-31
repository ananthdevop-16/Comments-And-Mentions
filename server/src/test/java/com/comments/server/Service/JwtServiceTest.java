package com.comments.server.Service;

import com.comments.server.Config.JwtProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {

    @Mock
    private JwtEncoder jwtEncoder;

    @Mock
    private JwtProperties jwtProperties;

    @InjectMocks
    private JwtService jwtService;

    @Test
    void generateToken_encodesClaimsWithConfiguredIssuerAndExpiration() {
        when(jwtProperties.getIssuer()).thenReturn("comments-app");
        when(jwtProperties.getExpirationSeconds()).thenReturn(1800L);

        Jwt encodedJwt = new Jwt("encoded.jwt.value", Instant.now(), Instant.now().plusSeconds(1800),
                Map.of("alg", "RS256"), Map.of("sub", "99"));
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(encodedJwt);

        String token = jwtService.generateToken(99L);

        assertThat(token).isEqualTo("encoded.jwt.value");

        ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(captor.capture());

        JwtEncoderParameters params = captor.getValue();
        assertThat(params.getJwsHeader().getAlgorithm()).isEqualTo(SignatureAlgorithm.RS256);
        assertThat(params.getClaims().getSubject()).isEqualTo("99");
        assertThat(params.getClaims().getClaimAsString("iss")).isEqualTo("comments-app");
        assertThat(params.getClaims().getExpiresAt())
                .isEqualTo(params.getClaims().getIssuedAt().plusSeconds(1800L));
    }
}
