package com.comments.server.Service;

import com.comments.server.dto.response.NotificationResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.dto.response.UserResponse;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Notification;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.Exception.InvalidNotificationFilterException;
import com.comments.server.Repository.NotificationRepository;
import com.comments.server.specification.NotificationSpecification;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationHistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;

    public PageResponse<NotificationResponse> getNotifications(
            Long userId,
            NotificationStatus status,
            Instant from,
            Instant to,
            int page,
            int size
    ) {

        validateFilters(userId, from, to, page, size);

        Specification<Notification> specification =
                NotificationSpecification.withFilters(
                        userId,
                        status,
                        toLocalDateTime(from),
                        toLocalDateTime(to)
                );

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        //Combines both the filtering conditions and pagination information.
        Page<Notification> notifications =
                notificationRepository.findAll(
                        specification,
                        pageable
                );

        Page<NotificationResponse> response =
                notifications.map(this::toNotificationResponse);

        return PageResponse.from(response);
    }

    private void validateFilters(
            Long userId,
            Instant from,
            Instant to,
            int page,
            int size
    ) {

        if (userId != null && userId <= 0) {

            throw new InvalidNotificationFilterException(
                    "User ID must be positive"
            );
        }

        if (from != null && to != null
                && !from.isBefore(to)) {

            throw new InvalidNotificationFilterException(
                    "From timestamp must be earlier than to timestamp"
            );
        }

        if (page < 0) {

            throw new InvalidNotificationFilterException(
                    "Page number must not be negative"
            );
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {

            throw new InvalidNotificationFilterException(
                    "Page size must be between 1 and 100"
            );
        }
    }

    private NotificationResponse toNotificationResponse(
            Notification notification
    ) {

        AppUser user = notification.getUser();

        return NotificationResponse.builder()
                .id(notification.getId())
                .commentId(notification.getComment().getId())
                .user(
                        new UserResponse(
                                user.getId(),
                                user.getUsername(),
                                user.getDisplayName()
                        )
                )
                .channel(notification.getChannel())
                .status(notification.getStatus())
                .attempts(notification.getAttempts())
                .lastError(notification.getLastError())
                .createdAt(toInstant(notification.getCreatedAt()))
                .updatedAt(toInstant(notification.getUpdatedAt()))
                .sentAt(toInstant(notification.getSentAt()))
                .build();
    }

    private LocalDateTime toLocalDateTime(Instant instant) {

        return instant == null
                ? null
                : LocalDateTime.ofInstant(
                instant,
                ZoneOffset.UTC
        );
    }

    private Instant toInstant(LocalDateTime dateTime) {

        return dateTime == null
                ? null
                : dateTime.toInstant(ZoneOffset.UTC);
    }
}