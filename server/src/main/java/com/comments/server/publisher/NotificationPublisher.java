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

        NotificationMessage message =
                new NotificationMessage(notificationId);

        CorrelationData correlationData =
                new CorrelationData(
                        notificationId + "-" + UUID.randomUUID()
                );

        rabbitTemplate.convertAndSend(
                RabbitMQConfig.NOTIFICATION_EXCHANGE,
                RabbitMQConfig.EMAIL_ROUTING_KEY,
                message,
                amqpMessage -> {//It executes after the Java object is converted into an AMQP message but before that message is published to RabbitMQ.

                    amqpMessage.getMessageProperties()
                            .setDeliveryMode(
                                    MessageDeliveryMode.PERSISTENT
                            );

                    amqpMessage.getMessageProperties()
                            .setHeader(
                                    "notificationId",
                                    notificationId
                            );

                    return amqpMessage;
                },
                correlationData
        );

        log.info(
                "Notification publish requested: {}, correlationId: {}",
                notificationId,
                correlationData.getId()
        );
    }
}
