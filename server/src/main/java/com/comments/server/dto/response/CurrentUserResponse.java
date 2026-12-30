package com.comments.server.dto.response;

import com.comments.server.enums.Role;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CurrentUserResponse {

    private final Long id;

    private final String username;

    private final String displayName;

    private final Role role;
}