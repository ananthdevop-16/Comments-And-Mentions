package com.comments.server.Controller;

import com.comments.server.dto.response.NotificationResponse;
import com.comments.server.dto.response.NotificationStatisticsResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.Service.NotificationHistoryService;
import com.comments.server.Service.NotificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationHistoryService notificationHistoryService;
    private final NotificationService notificationService;

    @GetMapping("/statistics")
    public ResponseEntity<NotificationStatisticsResponse> getStatistics(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        return ResponseEntity.ok(notificationHistoryService.getStatistics(userId, from, to));
    }

    @PostMapping("/{notificationId}/retry")
    public ResponseEntity<Void> retryNotification(@PathVariable Long notificationId) {
        notificationService.retryNotification(notificationId);
        return ResponseEntity.accepted().build();
    }

    @GetMapping
    public ResponseEntity<PageResponse<NotificationResponse>>
    getNotifications(

            @RequestParam(required = false)
            Long userId,

            @RequestParam(required = false)
            NotificationStatus status,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant from,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant to,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        PageResponse<NotificationResponse> response =
                notificationHistoryService.getNotifications(
                        userId,
                        status,
                        from,
                        to,
                        page,
                        size
                );

        return ResponseEntity.ok(response);
    }
}
