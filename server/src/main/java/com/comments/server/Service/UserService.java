package com.comments.server.Service;

import com.comments.server.Security.CurrentUser;
import com.comments.server.dto.request.ResolveUsernamesRequest;
import com.comments.server.dto.response.CurrentUserResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.dto.response.ResolveUsernamesResponse;
import com.comments.server.dto.response.UserResponse;
import com.comments.server.Entity.AppUser;
import com.comments.server.Repository.AppUserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final AppUserRepository appUserRepository;

    private final CurrentUser currentUser;

    public PageResponse<UserResponse> searchUsers(
            String query,
            int page,
            int size
    ) {

        String keyword = query == null
                ? ""
                : query.trim();

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.asc("username"),
                        Sort.Order.asc("id")
                )
        );

        Page<AppUser> users;

        if (keyword.isEmpty()) {

            users = appUserRepository.findAll(pageable);

        } else {

            users = appUserRepository
                    .findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(
                            keyword,
                            keyword,
                            pageable
                    );
        }

        Page<UserResponse> responsePage =
                users.map(this::toUserResponse);

        return PageResponse.from(responsePage);
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser() {

        Long userId = currentUser.getUserId();

        AppUser appUser = appUserRepository
                .findById(userId)
                .orElseThrow(() ->
                        new InvalidBearerTokenException(
                                "Authenticated user no longer exists"
                        )
                );

        return CurrentUserResponse.builder()
                .id(appUser.getId())
                .username(appUser.getUsername())
                .displayName(appUser.getDisplayName())
                .role(appUser.getRole())
                .build();
    }
    private UserResponse toUserResponse(AppUser user) {

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName()
        );
    }

    @Transactional(readOnly = true)
    public ResolveUsernamesResponse resolveUsernames(
            ResolveUsernamesRequest request
    ) {

        List<String> usernames = request.usernames()
                .stream()
                .map(username -> username.trim()
                        .toLowerCase(Locale.ROOT))
                .distinct()
                .toList();

        List<String> existingUsernames = appUserRepository
                .findExistingUsernames(usernames)
                .stream()
                .map(username -> username.toLowerCase(Locale.ROOT))
                .distinct()
                .toList();

        return new ResolveUsernamesResponse(existingUsernames);
    }
}