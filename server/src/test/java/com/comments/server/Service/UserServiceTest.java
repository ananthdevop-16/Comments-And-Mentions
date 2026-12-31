package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Repository.AppUserRepository;
import com.comments.server.Security.CurrentUser;
import com.comments.server.dto.response.CurrentUserResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.dto.response.UserResponse;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private CurrentUser currentUser;

    @InjectMocks
    private UserService userService;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void searchUsers_blankOrNullQuery_callsFindAll(String query) {
        AppUser user = new AppUser();
        user.setId(1L);
        user.setUsername("alice");
        user.setDisplayName("Alice");

        when(appUserRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user)));

        PageResponse<UserResponse> result = userService.searchUsers(query, 0, 10);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUsername()).isEqualTo("alice");
        assertThat(result.getContent().get(0).getDisplayName()).isEqualTo("Alice");
        verify(appUserRepository).findAll(any(Pageable.class));
        verify(appUserRepository, never())
                .findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(any(), any(), any());
    }

    @Test
    void searchUsers_nonBlankQuery_trimsAndSearchesByUsernameOrDisplayName() {
        AppUser user = new AppUser();
        user.setId(2L);
        user.setUsername("bob");
        user.setDisplayName("Bob Builder");

        when(appUserRepository.findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(
                eq("bob"), eq("bob"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user)));

        PageResponse<UserResponse> result = userService.searchUsers("  bob  ", 1, 5);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(2L);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(appUserRepository).findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(
                eq("bob"), eq("bob"), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    void getCurrentUser_existingUser_returnsCurrentUserResponse() {
        when(currentUser.getUserId()).thenReturn(10L);
        AppUser user = new AppUser();
        user.setId(10L);
        user.setUsername("alice");
        user.setDisplayName("Alice Smith");
        user.setRole(Role.USER);
        when(appUserRepository.findById(10L)).thenReturn(Optional.of(user));

        CurrentUserResponse response = userService.getCurrentUser();

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getUsername()).isEqualTo("alice");
        assertThat(response.getDisplayName()).isEqualTo("Alice Smith");
        assertThat(response.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void getCurrentUser_missingUser_throwsInvalidBearerTokenException() {
        when(currentUser.getUserId()).thenReturn(999L);
        when(appUserRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getCurrentUser())
                .isInstanceOf(InvalidBearerTokenException.class)
                .hasMessage("Authenticated user no longer exists");
    }
}
