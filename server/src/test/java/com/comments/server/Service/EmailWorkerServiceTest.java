package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;
import com.comments.server.Exception.InvalidTemplateException;
import com.comments.server.Repository.CommentRepository;
import com.comments.server.Repository.MentionRepository;
import com.comments.server.Repository.NotificationRepository;
import com.comments.server.dto.RenderEmail;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.event.NotificationRetryEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.MailSendException;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailWorkerServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private MentionRepository mentionRepository;

    @Mock
    private EmailTemplateService emailTemplateService;

    @Mock
    private EmailService emailService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private CommentRepository commentRepository;

    private EmailWorkerService workerService;

    @BeforeEach
    void setUp() {
        workerService = new EmailWorkerService(
                notificationRepository, new NotificationEligibility(mentionRepository),
                emailTemplateService, emailService, eventPublisher, commentRepository);
    }

    @Test
    void processNotification_notFound_returnsEarly() {
        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.empty());

        workerService.processNotification(1L);

        verifyNoInteractions(commentRepository, emailTemplateService, emailService, eventPublisher);
    }

    @Test
    void processNotification_alreadySent_skipsProcessing() {
        Comment comment = new Comment();
        comment.setId(10L);
        Notification notification = new Notification();
        notification.setId(1L);
        notification.setStatus(NotificationStatus.SENT);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));

        workerService.processNotification(1L);

        verifyNoInteractions(emailTemplateService, emailService, eventPublisher);
    }

    @Test
    void processNotification_maxAttemptsReached_marksAsFailed() {
        Comment comment = new Comment();
        comment.setId(10L);
        Notification notification = new Notification();
        notification.setId(1L);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(3);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));

        workerService.processNotification(1L);

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getLastError()).isEqualTo("Maximum email attempts reached");
        verifyNoInteractions(emailTemplateService, emailService, eventPublisher);
    }

    @Test
    void processNotification_eligibleAndEmailSucceeds_marksAsSent() {
        AppUser recipient = new AppUser();
        recipient.setId(2L);
        recipient.setEmail("bob@example.com");

        AppUser author = new AppUser();
        author.setId(99L);
        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        Notification notification = new Notification();
        notification.setId(1L);
        notification.setUser(recipient);
        notification.setComment(comment);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(0);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));
        when(mentionRepository.findMentionForRead(10L, 2L))
                .thenReturn(Optional.of(new com.comments.server.Entity.Mention()));

        RenderEmail rendered = new RenderEmail("Subject", "Body");
        when(emailTemplateService.renderMentionEmail(notification)).thenReturn(rendered);

        workerService.processNotification(1L);

        verify(emailService).sendEmail("bob@example.com", rendered);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(notification.getSentAt()).isNotNull();
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void processNotification_mailExceptionOnFirstAttempt_schedulesRetry() {
        AppUser recipient = new AppUser();
        recipient.setId(2L);
        recipient.setEmail("bob@example.com");

        AppUser author = new AppUser();
        author.setId(99L);
        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        Notification notification = new Notification();
        notification.setId(1L);
        notification.setUser(recipient);
        notification.setComment(comment);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(0);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));
        when(mentionRepository.findMentionForRead(10L, 2L))
                .thenReturn(Optional.of(new com.comments.server.Entity.Mention()));

        RenderEmail rendered = new RenderEmail("Subject", "Body");
        when(emailTemplateService.renderMentionEmail(notification)).thenReturn(rendered);
        doThrow(new MailSendException("SMTP timeout")).when(emailService).sendEmail("bob@example.com", rendered);

        workerService.processNotification(1L);

        assertThat(notification.getAttempts()).isEqualTo(1);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.QUEUED);
        verify(eventPublisher).publishEvent(new NotificationRetryEvent(1L));

        // A duplicate delivery during the retry delay must not consume an attempt.
        notification.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        workerService.processNotification(1L);
        assertThat(notification.getAttempts()).isOne();
        verify(emailService, times(1)).sendEmail("bob@example.com", rendered);
        verifyNoMoreInteractions(eventPublisher);

        notification.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        workerService.processNotification(1L);
        assertThat(notification.getAttempts()).isEqualTo(2);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.QUEUED);
        verify(eventPublisher, times(2)).publishEvent(new NotificationRetryEvent(1L));
    }

    @Test
    void processNotification_invalidTemplateException_marksAsFailedWithoutRetry() {
        AppUser recipient = new AppUser();
        recipient.setId(2L);
        recipient.setEmail("bob@example.com");

        AppUser author = new AppUser();
        author.setId(99L);
        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        Notification notification = new Notification();
        notification.setId(1L);
        notification.setUser(recipient);
        notification.setComment(comment);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(0);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));
        when(mentionRepository.findMentionForRead(10L, 2L))
                .thenReturn(Optional.of(new com.comments.server.Entity.Mention()));
        when(emailTemplateService.renderMentionEmail(notification))
                .thenThrow(new InvalidTemplateException("Bad template"));

        workerService.processNotification(1L);

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getLastError()).isEqualTo("Invalid mention email template");
        verifyNoInteractions(emailService, eventPublisher);
    }

    @Test
    void processNotification_deletedComment_marksAsFailedWithoutSendingEmail() {
        AppUser recipient = new AppUser();
        recipient.setId(2L);
        AppUser author = new AppUser();
        author.setId(99L);

        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);
        comment.setDeleted(true);

        Notification notification = new Notification();
        notification.setId(1L);
        notification.setUser(recipient);
        notification.setComment(comment);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(0);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));

        workerService.processNotification(1L);

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getLastError()).isEqualTo("Comment deleted before delivery");
        verifyNoInteractions(emailTemplateService, emailService, eventPublisher);
    }

    @Test
    void processNotification_mentionRemoved_marksAsFailedWithoutSendingEmail() {
        AppUser recipient = new AppUser();
        recipient.setId(2L);
        AppUser author = new AppUser();
        author.setId(99L);

        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        Notification notification = new Notification();
        notification.setId(1L);
        notification.setUser(recipient);
        notification.setComment(comment);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(0);

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));
        when(mentionRepository.findMentionForRead(10L, 2L)).thenReturn(Optional.empty());

        workerService.processNotification(1L);

        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(notification.getLastError()).isEqualTo("Mention removed before delivery");
        verifyNoInteractions(emailTemplateService, emailService, eventPublisher);
    }

    @Test
    void processNotification_mailExceptionOnThirdAttempt_marksAsFailedWithoutRetry() {
        AppUser recipient = new AppUser();
        recipient.setId(2L);
        recipient.setEmail("bob@example.com");
        AppUser author = new AppUser();
        author.setId(99L);

        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        Notification notification = new Notification();
        notification.setId(1L);
        notification.setUser(recipient);
        notification.setComment(comment);
        notification.setStatus(NotificationStatus.QUEUED);
        notification.setAttempts(2);
        notification.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));

        when(notificationRepository.findCommentIdByNotificationId(1L)).thenReturn(Optional.of(10L));
        when(commentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(comment));
        when(notificationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(notification));
        when(mentionRepository.findMentionForRead(10L, 2L))
                .thenReturn(Optional.of(new com.comments.server.Entity.Mention()));

        RenderEmail rendered = new RenderEmail("Subject", "Body");
        when(emailTemplateService.renderMentionEmail(notification)).thenReturn(rendered);
        doThrow(new MailSendException("SMTP down")).when(emailService).sendEmail("bob@example.com", rendered);

        workerService.processNotification(1L);

        assertThat(notification.getAttempts()).isEqualTo(3);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.FAILED);
        verifyNoInteractions(eventPublisher);
    }
}
