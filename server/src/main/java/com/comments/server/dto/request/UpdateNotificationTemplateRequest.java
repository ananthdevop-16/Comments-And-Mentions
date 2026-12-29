package com.comments.server.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateNotificationTemplateRequest {

    @NotBlank(message = "Subject must not be blank")
    @Size(
            max = 255,
            message = "Subject must not exceed 255 characters"
    )
    private String subject;

    @NotBlank(message = "Body must not be blank")
    @Size(
            max = 10000,
            message = "Body must not exceed 10000 characters"
    )
    private String body;
}