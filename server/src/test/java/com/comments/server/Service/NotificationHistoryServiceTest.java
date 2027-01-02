package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;
import com.comments.server.Exception.InvalidNotificationFilterException;
import com.comments.server.Repository.NotificationRepository;
import com.comments.server.dto.NotificationStatusCount;
import com.comments.server.dto.response.NotificationResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationHistoryServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationHistoryService service;

    @Test
    void statisticsUsesUtcBoundariesAndIncludesQueuedInPercentages() {
        Instant from = Instant.parse("2027-01-01T00:30:00+05:30");
        Instant to = Instant.parse("2027-01-02T00:00:00Z");
        when(notificationRepository.countByStatusForFilters(7L,
                LocalDateTime.of(2026, 12, 31, 19, 0), LocalDateTime.of(2027, 1, 2, 0, 0)))
                .thenReturn(List.of(
                        new NotificationStatusCount(NotificationStatus.FAILED, 1),
                        new NotificationStatusCount(NotificationStatus.QUEUED, 3),
                        new NotificationStatusCount(NotificationStatus.SENT, 2)));

        var result = service.getStatistics(7L, from, to);

        assertThat(result.totalCount()).isEqualTo(6);
        assertThat(result.statusCounts()).containsEntry(NotificationStatus.QUEUED, 3L)
                .containsEntry(NotificationStatus.SENT, 2L)
                .containsEntry(NotificationStatus.FAILED, 1L);
        assertThat(result.sentPercentage()).isEqualByComparingTo("33.33");
        assertThat(result.failedPercentage()).isEqualByComparingTo("16.67");
        verifyNoMoreInteractions(notificationRepository);
    }

    @Test
    void statisticsEmptyResultsIncludeEveryStatus() {
        var result = service.getStatistics(null, null, null);

        assertThat(result.totalCount()).isZero();
        assertThat(result.statusCounts()).containsOnlyKeys(NotificationStatus.values());
        assertThat(result.statusCounts().values()).containsOnly(0L);
        assertThat(result.sentPercentage()).isZero();
        assertThat(result.failedPercentage()).isZero();
        verify(notificationRepository).countByStatusForFilters(null, null, null);
    }

    @Test
    void statisticsValidatesBeforeQuerying() {
        Instant now = Instant.EPOCH;
        assertThatThrownBy(() -> service.getStatistics(0L, null, null))
                .isInstanceOf(InvalidNotificationFilterException.class);
        assertThatThrownBy(() -> service.getStatistics(null, now, now))
                .isInstanceOf(InvalidNotificationFilterException.class);
        assertThatThrownBy(() -> service.getStatistics(null, now, now.minusSeconds(1)))
                .isInstanceOf(InvalidNotificationFilterException.class);
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void getNotifications_validFilters_returnsMappedPage() {
        AppUser user = new AppUser();
        user.setId(7L);
        user.setUsername("bob");
        user.setDisplayName("Bob");

        Comment comment = new Comment();
        comment.setId(15L);

        Notification notification = new Notification();
        notification.setId(100L);
        notification.setUser(user);
        notification.setComment(comment);
        notification.setChannel(NotificationChannel.EMAIL);
        notification.setStatus(NotificationStatus.SENT);
        notification.setAttempts(1);
        notification.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));

        when(notificationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(notification)));

        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-01-02T00:00:00Z");

        PageResponse<NotificationResponse> result = service.getNotifications(
                7L, NotificationStatus.SENT, from, to, 0, 20);

        assertThat(result.getContent()).hasSize(1);
        NotificationResponse item = result.getContent().get(0);
        assertThat(item.getId()).isEqualTo(100L);
        assertThat(item.getCommentId()).isEqualTo(15L);
        assertThat(item.getUser().getUsername()).isEqualTo("bob");
        assertThat(item.getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    void getNotifications_nonPositiveUserId_throwsInvalidFilter(long userId) {
        assertThatThrownBy(() -> service.getNotifications(userId, null, null, null, 0, 10))
                .isInstanceOf(InvalidNotificationFilterException.class)
                .hasMessage("User ID must be positive");
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void getNotifications_fromNotBeforeTo_throwsInvalidFilter() {
        Instant t = Instant.parse("2026-01-01T12:00:00Z");
        assertThatThrownBy(() -> service.getNotifications(null, null, t, t, 0, 10))
                .isInstanceOf(InvalidNotificationFilterException.class)
                .hasMessage("From timestamp must be earlier than to timestamp");
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void getNotifications_negativePage_throwsInvalidFilter() {
        assertThatThrownBy(() -> service.getNotifications(null, null, null, null, -1, 10))
                .isInstanceOf(InvalidNotificationFilterException.class)
                .hasMessage("Page number must not be negative");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void getNotifications_invalidSize_throwsInvalidFilter(int size) {
        assertThatThrownBy(() -> service.getNotifications(null, null, null, null, 0, size))
                .isInstanceOf(InvalidNotificationFilterException.class)
                .hasMessage("Page size must be between 1 and 100");
    }
}
