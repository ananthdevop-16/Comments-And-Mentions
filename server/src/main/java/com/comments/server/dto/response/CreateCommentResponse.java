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

    public CreateCommentResponse() {
    }

    public CreateCommentResponse(Long id, Long parentId, List<MentionResponse> mentions) {
        this.id = id;
        this.parentId = parentId;
        this.mentions = mentions;
    }

    public Long getId() {
        return id;
    }

    public Long getParentId() {
        return parentId;
    }

    public List<MentionResponse> getMentions() {
        return mentions;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public void setParentId(Long parentId) {
        this.parentId = parentId;
    }

    public void setMentions(List<MentionResponse> mentions) {
        this.mentions = mentions;
    }
}