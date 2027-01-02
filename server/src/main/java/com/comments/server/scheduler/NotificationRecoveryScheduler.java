package com.comments.server.scheduler;

import com.comments.server.enums.NotificationStatus;
import com.comments.server.publisher.NotificationPublisher;
import com.comments.server.Repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Component
@Profile("!bulk")
@RequiredArgsConstructor
@Slf4j
public class NotificationRecoveryScheduler {

    private final NotificationRepository notificationRepository;

    private final NotificationPublisher notificationPublisher;

    @Value("${app.notification.recovery.batch-size:100}")
    private int batchSize; //Maximum notifications retrieved per execution

    @Value("${app.notification.recovery.age-seconds:60}")
    private long recoveryAgeSeconds; //Minimum time since last notification update


    @Scheduled(
            fixedDelayString =
                    "${app.notification.recovery.delay-ms:30000}",//Wait 30 seconds between executions
            initialDelayString =
                    "${app.notification.recovery.initial-delay-ms:30000}"//Wait 30 seconds before first execution
    )
    public void recoverQueuedNotifications() {

        //
        LocalDateTime cutoff = LocalDateTime
                .now(ZoneOffset.UTC)
                .minusSeconds(recoveryAgeSeconds);//get 60 seconds before notification update

        List<Long> notificationIds =
                notificationRepository.findRecoverableNotificationIds(
                        NotificationStatus.QUEUED,
                        cutoff,
                        PageRequest.of(0, batchSize)
                );

        if (notificationIds.isEmpty()) {
            return;
        }

        log.info(
                "Found {} notifications eligible for recovery",
                notificationIds.size()
        );

        for (Long notificationId : notificationIds) {

            try {

                notificationPublisher.publishNotification(
                        notificationId
                );

                log.debug(
                        "Recovery publish requested for notification {}",
                        notificationId
                );

            } catch (AmqpException ex) {

                log.error(
                        "Recovery publishing failed for notification {}",
                        notificationId,
                        ex
                );

                break;
            }
        }
    }
}
