package com.comments.server.Service;

import com.comments.server.dto.response.NotificationResponse;
import com.comments.server.dto.NotificationStatusCount;
import com.comments.server.dto.response.NotificationStatisticsResponse;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumMap;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationHistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;

    public NotificationStatisticsResponse getStatistics(Long userId, Instant from, Instant to) {
        validateFilters(userId, from, to);

        EnumMap<NotificationStatus, Long> counts = new EnumMap<>(NotificationStatus.class);
        for (NotificationStatus status : NotificationStatus.values()) {
            counts.put(status, 0L);
        }

        long total = 0;
        for (NotificationStatusCount row : notificationRepository.countByStatusForFilters(
                userId, toLocalDateTime(from), toLocalDateTime(to))) {
            counts.put(row.status(), row.count());
            total += row.count();
        }

        return new NotificationStatisticsResponse(
                total, counts,
                percentage(counts.get(NotificationStatus.SENT), total),
                percentage(counts.get(NotificationStatus.FAILED), total)
        );
    }

    private BigDecimal percentage(long count, long total) {
        if (total == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(count).movePointRight(2)
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }

    public PageResponse<NotificationResponse> getNotifications(
            Long userId,
            NotificationStatus status,
            Instant from,
            Instant to,
            int page,
            int size
    ) {

        validateFilters(userId, from, to);
        validatePagination(page, size);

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
            Instant to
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

    }

    private void validatePagination(int page, int size) {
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
