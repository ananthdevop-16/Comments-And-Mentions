package com.comments.server.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateCommentRequest {

    @NotBlank(message = "Comment body must not be blank")
    @Size(
            max = 5000,
            message = "Comment body must not exceed 5000 characters"
    )
    private String body;

    @Positive(message = "Parent ID must be positive")
    private Long parentId;
}