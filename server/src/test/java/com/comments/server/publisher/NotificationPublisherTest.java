package com.comments.server.publisher;

import com.comments.server.Config.RabbitMQConfig;
import com.comments.server.message.NotificationMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private NotificationPublisher publisher;

    @Test
    void publishNotification_sendsToNotificationExchange() {
        publisher.publishNotification(42L);

        ArgumentCaptor<NotificationMessage> msgCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        ArgumentCaptor<CorrelationData> corrCaptor = ArgumentCaptor.forClass(CorrelationData.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.NOTIFICATION_EXCHANGE),
                eq(RabbitMQConfig.EMAIL_ROUTING_KEY),
                msgCaptor.capture(),
                org.mockito.ArgumentMatchers.any(MessagePostProcessor.class),
                corrCaptor.capture()
        );
        assertThat(msgCaptor.getValue().notificationId()).isEqualTo(42L);
        assertThat(corrCaptor.getValue().getId()).startsWith("42-");
    }

    @Test
    void publishRetryNotification_sendsToRetryExchange() {
        publisher.publishRetryNotification(77L);

        ArgumentCaptor<NotificationMessage> msgCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.RETRY_EXCHANGE),
                eq(RabbitMQConfig.EMAIL_RETRY_ROUTING_KEY),
                msgCaptor.capture(),
                org.mockito.ArgumentMatchers.any(MessagePostProcessor.class),
                org.mockito.ArgumentMatchers.any(CorrelationData.class)
        );
        assertThat(msgCaptor.getValue().notificationId()).isEqualTo(77L);
    }
}
