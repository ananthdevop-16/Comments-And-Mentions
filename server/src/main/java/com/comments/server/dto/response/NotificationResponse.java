package com.comments.server.dto.response;

import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
public class NotificationResponse {

    private Long id;

    private Long commentId;

    private UserResponse user;

    private NotificationChannel channel;

    private NotificationStatus status;

    private int attempts;

    private String lastError;

    private Instant createdAt;

    private Instant updatedAt;

    private Instant sentAt;
}