package com.comments.server.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateCommentRequest {

    @NotBlank(message = "Comment body must not be blank")
    @Size(
            max = 5000,
            message = "Comment body must not exceed 5000 characters"
    )
    private String body;

    @NotNull(message = "Version is required")
    @PositiveOrZero(message = "Version must not be negative")
    private Long version;
}