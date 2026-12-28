package com.comments.server.event;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

import org.springframework.transaction.event.TransactionPhase;

import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
public class NotificationEventListener {

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )//This annotation instructs Spring to execute the listener only after the associated transaction commits successfully.
    public void handleNotificationCreated(
            NotificationCreatedEvent event
    ) {

        log.info(
                "Notification committed. Ready for publishing: {}",
                event.notificationId()
        );

        // RabbitMQ publishing will be implemented on future.
    }
}