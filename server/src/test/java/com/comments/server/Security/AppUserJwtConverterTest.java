package com.comments.server.Security;

import com.comments.server.Entity.AppUser;
import com.comments.server.Repository.AppUserRepository;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppUserJwtConverterTest {

    @Mock
    private AppUserRepository appUserRepository;

    @InjectMocks
    private AppUserJwtConverter converter;

    private Jwt jwtWithSubject(String subject) {
        return new Jwt("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"), Map.of("sub", subject));
    }

    @Test
    void convert_validUserAndAdminRole_returnsJwtAuthenticationToken() {
        AppUser user = new AppUser();
        user.setId(5L);
        user.setRole(Role.ADMIN);
        when(appUserRepository.findById(5L)).thenReturn(Optional.of(user));

        AbstractAuthenticationToken token = converter.convert(jwtWithSubject("5"));

        assertThat(token.getName()).isEqualTo("5");
        assertThat(token.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "0", "-1"})
    void convert_invalidSubject_throwsInvalidBearerTokenException(String subject) {
        assertThatThrownBy(() -> converter.convert(jwtWithSubject(subject)))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("Invalid user ID in token");
    }

    @Test
    void convert_missingUser_throwsInvalidBearerTokenException() {
        when(appUserRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> converter.convert(jwtWithSubject("99")))
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("User does not exist");
    }
}
