package com.comments.server.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Builder
public class CreateCommentResponse {

    private Long id;

    private Long parentId;

    @Builder.Default
    private List<MentionResponse> mentions = new ArrayList<>(); //List of users mentioned in the newly created comment, represented as DTOs.
}