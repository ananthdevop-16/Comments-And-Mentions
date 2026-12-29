package com.comments.server.consumer;

import com.comments.server.Config.RabbitMQConfig;
import com.comments.server.message.NotificationMessage;
import com.comments.server.Service.EmailWorkerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationConsumer {

    private final EmailWorkerService emailWorkerService;

    @RabbitListener(
            id = "notificationEmailConsumer",
            queues = RabbitMQConfig.EMAIL_QUEUE,
            autoStartup = "${app.notification.consumer.enabled:false}"
    )
    public void consumeNotification(
            NotificationMessage message
    ) {

        if (message == null
                || message.notificationId() == null
                || message.notificationId() <= 0) {

            throw new AmqpRejectAndDontRequeueException(
                    "Invalid notification message"
            );
        }

        Long notificationId = message.notificationId();

        log.info(
                "Received notification message: {}",
                notificationId
        );

        emailWorkerService.processNotification(
                notificationId
        );

        log.debug(
                "Notification message processing completed: {}",
                notificationId
        );
    }
}