package com.comments.server.Service;

import com.comments.server.Repository.CommentRepository;
import com.comments.server.dto.RenderEmail;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.Exception.InvalidTemplateException;
import com.comments.server.Exception.ItemNotFoundException;
import com.comments.server.Exception.NotificationTemplateNotFoundException;
import com.comments.server.Repository.MentionRepository;
import com.comments.server.Repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.comments.server.Config.RabbitMQConfig;
import com.comments.server.event.NotificationRetryEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailWorkerService {

    private static final int MAX_ATTEMPTS = 3;

    private final NotificationRepository notificationRepository;

    private final MentionRepository mentionRepository;

    private final EmailTemplateService emailTemplateService;

    private final EmailService emailService;

    private final ApplicationEventPublisher eventPublisher;

    private final CommentRepository commentRepository;

    @Transactional
    public void processNotification(Long notificationId) {

        Optional<Long> optionalCommentId =
                notificationRepository
                        .findCommentIdByNotificationId(
                                notificationId
                        );

        if (optionalCommentId.isEmpty()) {

            log.warn(
                    "Notification {} not found",
                    notificationId
            );

            return;
        }

        Long commentId = optionalCommentId.get();

        // Lock 1: Comment
        Optional<Comment> optionalComment =
                commentRepository.findByIdForUpdate(
                        commentId
                );

        if (optionalComment.isEmpty()) {

            log.warn(
                    "Comment {} not found for notification {}",
                    commentId,
                    notificationId
            );

            return;
        }

        Comment comment = optionalComment.get();

        // Lock 2: Notification
        Optional<Notification> optionalNotification =
                notificationRepository
                        .findByIdForUpdate(notificationId);

        if (optionalNotification.isEmpty()) {

            log.warn(
                    "Notification {} not found",
                    notificationId
            );

            return;
        }

        Notification notification =
                optionalNotification.get();

        if (notification.getStatus()
                != NotificationStatus.QUEUED) {

            log.debug(
                    "Skipping notification {} with status {}",
                    notificationId,
                    notification.getStatus()
            );

            return;
        }

        if (notification.getAttempts() >= MAX_ATTEMPTS) {

            markAsFailed(
                    notification,
                    "Maximum email attempts reached"
            );

            return;
        }

        if (!validateNotificationEligibility(
                notification,
                comment
        )) {
            return;
        }

        if (!isRetryDue(notification)) {

            log.debug(
                    "Skipping notification {} because retry is not due",
                    notificationId
            );

            return;
        }

        RenderEmail renderedEmail;

        try {

            renderedEmail =
                    emailTemplateService.renderMentionEmail(
                            notification
                    );

        } catch (NotificationTemplateNotFoundException ex) {

            markAsFailed(
                    notification,
                    "Mention email template not found"
            );

            return;

        } catch (InvalidTemplateException ex) {

            markAsFailed(
                    notification,
                    "Invalid mention email template"
            );

            return;

        } catch (ItemNotFoundException ex) {

            markAsFailed(
                    notification,
                    "Associated item not found"
            );

            return;
        }

        String recipientEmail =
                notification.getUser().getEmail();

        try {

            emailService.sendEmail(
                    recipientEmail,
                    renderedEmail
            );

        } catch (MailException ex) {

            handleEmailFailure(notification, ex);

            return;
        }

        markAsSent(notification);
    }


    private boolean validateNotificationEligibility(
            Notification notification,
            Comment comment
    ) {

        if (comment.isDeleted()) {

            markAsFailed(
                    notification,
                    "Comment deleted before delivery"
            );

            return false;
        }

        Long commentId = comment.getId();

        Long userId = notification.getUser().getId();

        if (comment.getAuthor().getId().equals(userId)) {

            markAsFailed(
                    notification,
                    "Self-mention notification is not allowed"
            );

            return false;
        }

        boolean mentionExists =
                mentionRepository
                        .findMentionForRead(
                                commentId,
                                userId
                        )
                        .isPresent();

        if (!mentionExists) {

            markAsFailed(
                    notification,
                    "Mention removed before delivery"
            );

            return false;
        }

        String recipientEmail =
                notification.getUser().getEmail();

        if (recipientEmail == null
                || recipientEmail.isBlank()) {

            markAsFailed(
                    notification,
                    "Recipient email address is missing"
            );

            return false;
        }

        return true;
    }

    private void markAsFailed(
            Notification notification,
            String reason
    ) {

        notification.setStatus(
                NotificationStatus.FAILED
        );

        notification.setLastError(reason);

        log.warn(
                "Notification {} marked as FAILED: {}",
                notification.getId(),
                reason
        );
    }


    private void markAsSent(Notification notification) {

        notification.setStatus(
                NotificationStatus.SENT
        );

        notification.setSentAt(
                LocalDateTime.now(ZoneOffset.UTC)
        );

        notification.setLastError(null);

        log.info(
                "SMTP submission successful for notification {}",
                notification.getId()
        );
    }


    private void handleEmailFailure(
            Notification notification,
            MailException exception
    ) {

        int attempts =
                notification.getAttempts() + 1;

        notification.setAttempts(attempts);

        String errorMessage =
                buildErrorMessage(exception);

        notification.setLastError(errorMessage);

        if (attempts >= MAX_ATTEMPTS) {

            markAsFailed(
                    notification,
                    errorMessage
            );

            return;
        }

        notification.setStatus(
                NotificationStatus.QUEUED
        );

        eventPublisher.publishEvent(
                new NotificationRetryEvent(
                        notification.getId()
                )
        );

        log.warn(
                "Email attempt {} failed for notification {}. "
                        + "Retry requested after 30 seconds.",
                attempts,
                notification.getId()
        );
    }


    private String buildErrorMessage(
            MailException exception
    ) {

        return "Email submission failed: "
                + exception.getClass().getSimpleName();
    }

    private boolean isRetryDue(
            Notification notification
    ) {

        if (notification.getAttempts() == 0) {
            return true;
        }

        LocalDateTime nextAttemptAt =
                notification.getUpdatedAt()
                        .plusSeconds(
                                RabbitMQConfig.RETRY_DELAY_MS / 1000
                        );

        LocalDateTime now =
                LocalDateTime.now(ZoneOffset.UTC);

        return !now.isBefore(nextAttemptAt);
    }
}