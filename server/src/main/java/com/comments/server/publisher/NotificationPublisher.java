package com.comments.server.publisher;

import com.comments.server.Config.RabbitMQConfig;
import com.comments.server.message.NotificationMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationPublisher {

    private final RabbitTemplate rabbitTemplate;


    public void publishNotification(Long notificationId) {

        publish(
                notificationId,
                RabbitMQConfig.NOTIFICATION_EXCHANGE,
                RabbitMQConfig.EMAIL_ROUTING_KEY
        );
    }


    public void publishRetryNotification(Long notificationId) {

        publish(
                notificationId,
                RabbitMQConfig.RETRY_EXCHANGE,
                RabbitMQConfig.EMAIL_RETRY_ROUTING_KEY
        );
    }


    private void publish(
            Long notificationId,
            String exchange,
            String routingKey
    ) {

        NotificationMessage message =
                new NotificationMessage(notificationId);

        CorrelationData correlationData =
                new CorrelationData(
                        notificationId + "-" + UUID.randomUUID()
                );

        rabbitTemplate.convertAndSend(
                exchange,
                routingKey,
                message,
                amqpMessage -> {

                    amqpMessage
                            .getMessageProperties()
                            .setDeliveryMode(
                                    MessageDeliveryMode.PERSISTENT
                            );

                    amqpMessage
                            .getMessageProperties()
                            .setHeader(
                                    "notificationId",
                                    notificationId
                            );

                    return amqpMessage;
                },
                correlationData
        );

        log.info(
                "Notification publish requested. "
                        + "Notification ID: {}, Exchange: {}, "
                        + "Correlation ID: {}",
                notificationId,
                exchange,
                correlationData.getId()
        );
    }
}