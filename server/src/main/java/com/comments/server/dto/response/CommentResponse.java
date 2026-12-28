package com.comments.server.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Builder //It implements the Builder Design Pattern, allowing you to construct objects by specifying fields individually.
public class CommentResponse {

    private Long id;

    private Long parentId;

    private AuthorResponse author;

    private String body;

    private LocalDateTime createdAt;

    private LocalDateTime editedAt;

    private boolean deleted;

    private Long version;

    @Builder.Default //To avoid null values for the replies list when using the builder pattern, we initialize it with an empty ArrayList.
    private List<CommentResponse> replies = new ArrayList<>(); //Because every reply is also a comment, and each reply can have its own replies.
}