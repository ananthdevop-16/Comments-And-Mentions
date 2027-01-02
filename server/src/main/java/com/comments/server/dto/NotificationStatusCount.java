package com.comments.server.dto;

import com.comments.server.enums.NotificationStatus;

public record NotificationStatusCount(NotificationStatus status, long count) {
}
