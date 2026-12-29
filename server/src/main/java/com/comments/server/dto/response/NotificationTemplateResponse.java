package com.comments.server.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class NotificationTemplateResponse {

    private Long id;

    private String name;

    private String subject;

    private String body;
}