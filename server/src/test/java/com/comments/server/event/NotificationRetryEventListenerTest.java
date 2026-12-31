package com.comments.server.event;

import com.comments.server.publisher.NotificationPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationRetryEventListenerTest {

    @Mock
    private NotificationPublisher notificationPublisher;

    @InjectMocks
    private NotificationRetryEventListener listener;

    @Test
    void handleNotificationRetry_publishesRetryNotification() {
        listener.handleNotificationRetry(new NotificationRetryEvent(42L));

        verify(notificationPublisher).publishRetryNotification(42L);
    }

    @Test
    void handleNotificationRetry_amqpException_logsAndDoesNotRethrow() {
        doThrow(new AmqpConnectException(new RuntimeException("Broker down")))
                .when(notificationPublisher).publishRetryNotification(42L);

        listener.handleNotificationRetry(new NotificationRetryEvent(42L));

        verify(notificationPublisher).publishRetryNotification(42L);
    }
}
