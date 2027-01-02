package com.comments.server.event;

import com.comments.server.publisher.NotificationPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.amqp.AmqpException;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

import org.springframework.transaction.event.TransactionPhase;

import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Profile("!bulk")
@Slf4j
@RequiredArgsConstructor
public class NotificationEventListener {

    private final NotificationPublisher notificationPublisher;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )//This annotation instructs Spring to execute the listener only after the associated transaction commits successfully.
    public void handleNotificationCreated(
            NotificationCreatedEvent event
    ) {

        Long notificationId = event.notificationId();

        try {

            notificationPublisher.publishNotification(
                    notificationId
            );

        } catch (AmqpException ex) {

            log.error(
                    "Failed to publish notification {}. "
                            + "Notification remains available for recovery.",
                    notificationId,
                    ex
            );
        }
    }
}
