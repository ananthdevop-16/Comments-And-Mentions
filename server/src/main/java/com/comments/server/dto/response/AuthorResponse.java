package com.comments.server.dto.response;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AuthorResponse { //Return only the necessary author information instead of exposing the entire AppUser entity.

    private Long id;

    private String displayName;
}