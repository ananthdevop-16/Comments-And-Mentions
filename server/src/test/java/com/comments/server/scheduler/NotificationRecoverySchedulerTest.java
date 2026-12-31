package com.comments.server.scheduler;

import com.comments.server.Repository.NotificationRepository;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.publisher.NotificationPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationRecoverySchedulerTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationPublisher notificationPublisher;

    @InjectMocks
    private NotificationRecoveryScheduler scheduler;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(scheduler, "batchSize", 100);
        ReflectionTestUtils.setField(scheduler, "recoveryAgeSeconds", 60L);
    }

    @Test
    void recoverQueuedNotifications_noneFound_doesNotPublish() {
        when(notificationRepository.findRecoverableNotificationIds(
                eq(NotificationStatus.QUEUED), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of());

        scheduler.recoverQueuedNotifications();

        verifyNoInteractions(notificationPublisher);
    }

    @Test
    void recoverQueuedNotifications_stopsBatchAfterAmqpException() {
        when(notificationRepository.findRecoverableNotificationIds(
                eq(NotificationStatus.QUEUED), any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of(1L, 2L));

        doThrow(new AmqpConnectException(new RuntimeException("Broker down")))
                .when(notificationPublisher).publishNotification(1L);

        scheduler.recoverQueuedNotifications();

        verify(notificationPublisher).publishNotification(1L);
        verify(notificationPublisher, never()).publishNotification(2L);
    }
}
