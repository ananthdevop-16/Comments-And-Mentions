package com.comments.server.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LoginResponse {

    private final String accessToken;

    private final String tokenType;

    private final long expiresIn;
}