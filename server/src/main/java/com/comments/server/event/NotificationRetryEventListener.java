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
@RequiredArgsConstructor
@Slf4j
public class NotificationRetryEventListener {

    private final NotificationPublisher notificationPublisher;


    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleNotificationRetry(
            NotificationRetryEvent event
    ) {

        Long notificationId =
                event.notificationId();

        try {

            notificationPublisher
                    .publishRetryNotification(notificationId);

        } catch (AmqpException ex) {

            log.error(
                    "Failed to publish retry for notification {}. "
                            + "Notification remains available for recovery.",
                    notificationId,
                    ex
            );
        }
    }
}
