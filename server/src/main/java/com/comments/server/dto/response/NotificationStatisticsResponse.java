package com.comments.server.dto.response;

import com.comments.server.enums.NotificationStatus;

import java.math.BigDecimal;
import java.util.Map;

public record NotificationStatisticsResponse(
        long totalCount,
        Map<NotificationStatus, Long> statusCounts,
        BigDecimal sentPercentage,
        BigDecimal failedPercentage
) {
}
