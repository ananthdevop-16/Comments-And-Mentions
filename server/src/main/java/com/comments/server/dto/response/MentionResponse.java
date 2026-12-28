package com.comments.server.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class MentionResponse {

    private Long id;

    private String username;

    private String displayName;
}