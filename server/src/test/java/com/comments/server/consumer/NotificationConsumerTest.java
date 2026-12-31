package com.comments.server.consumer;

import com.comments.server.Service.EmailWorkerService;
import com.comments.server.message.NotificationMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class NotificationConsumerTest {

    @Mock
    private EmailWorkerService emailWorkerService;

    @InjectMocks
    private NotificationConsumer consumer;

    @Test
    void consumeNotification_validMessage_delegatesToWorkerService() {
        consumer.consumeNotification(new NotificationMessage(15L));

        verify(emailWorkerService).processNotification(15L);
    }

    @Test
    void consumeNotification_nullMessage_rejectsWithoutRequeue() {
        assertThatThrownBy(() -> consumer.consumeNotification(null))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(emailWorkerService);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, -5L})
    void consumeNotification_invalidNotificationId_rejectsWithoutRequeue(Long badId) {
        assertThatThrownBy(() -> consumer.consumeNotification(new NotificationMessage(badId)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(emailWorkerService);
    }
}
