package com.comments.server.Service;

import com.comments.server.dto.response.PageResponse;
import com.comments.server.dto.response.UserResponse;
import com.comments.server.Entity.AppUser;
import com.comments.server.Repository.AppUserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final AppUserRepository appUserRepository;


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


    private UserResponse toUserResponse(AppUser user) {

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName()
        );
    }
}