package com.comments.server.Controller;

import com.comments.server.AbstractIntegrationTest;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Mention;
import com.comments.server.Entity.Notification;
import com.comments.server.Service.NotificationService;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.enums.Role;
import com.comments.server.publisher.NotificationPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationRetryIT extends AbstractIntegrationTest {

    private static final String RETRY = "/api/notifications/{id}/retry";

    @MockitoBean
    private NotificationPublisher publisher;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private TransactionTemplate transactions;

    private String adminHeader;
    private Comment comment;
    private AppUser recipient;
    private Long id;

    @BeforeEach
    void createFailedNotification() throws Exception {
        AppUser admin = createUser("admin", "Admin", "admin@example.com", Role.ADMIN, "Pass123!");
        recipient = createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        adminHeader = "Bearer " + loginAndGetToken("admin", "Pass123!");
        comment = new Comment();
        comment.setItemType(ItemType.TASK);
        comment.setItemId(createItem(ItemType.TASK, "Task").getId());
        comment.setAuthor(admin);
        comment.setBody("Hi @bob");
        comment = commentRepository.save(comment);
        mentionRepository.save(new Mention(comment, recipient));

        Notification notification = new Notification(comment, recipient);
        notification.setStatus(NotificationStatus.FAILED);
        notification.setAttempts(3);
        notification.setLastError("SMTP unavailable");
        id = notificationRepository.save(notification).getId();
    }

    @Test
    void concurrentRequestsQueueTheSameRowOnlyOnce() throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        Callable<Integer> retry = () -> {
            start.await(10, TimeUnit.SECONDS);
            return mockMvc.perform(post(RETRY, id).header("Authorization", adminHeader))
                    .andReturn().getResponse().getStatus();
        };
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(retry);
            var second = executor.submit(retry);
            assertThat(java.util.List.of(first.get(), second.get()))
                    .containsExactlyInAnyOrder(202, 409);
        }

        Notification queued = notificationRepository.findById(id).orElseThrow();
        assertThat(queued.getStatus()).isEqualTo(NotificationStatus.QUEUED);
        assertThat(queued.getAttempts()).isZero();
        assertThat(queued.getLastError()).isNull();
        assertThat(notificationRepository.count()).isOne();
        verify(publisher).publishNotification(id);
        verifyNoMoreInteractions(publisher);
    }

    @Test
    void publishesOnlyAfterCommitAndRejectsAnAlreadyQueuedRetry() throws Exception {
        transactions.executeWithoutResult(tx -> {
            notificationService.retryNotification(id);
            notificationRepository.flush();
            verifyNoInteractions(publisher);
        });
        verify(publisher).publishNotification(id);
        mockMvc.perform(post(RETRY, id).header("Authorization", adminHeader))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only failed notifications can be retried"));
        assertThat(notificationRepository.findById(id).orElseThrow().getStatus())
                .isEqualTo(NotificationStatus.QUEUED);
        verifyNoMoreInteractions(publisher);
    }

    @Test
    void rollbackPreservesFailureAndDoesNotPublish() {
        transactions.executeWithoutResult(tx -> {
            notificationService.retryNotification(id);
            verifyNoInteractions(publisher);
            tx.setRollbackOnly();
        });
        assertUnchanged();
    }

    @Test
    void rejectsUnauthorizedMissingAndSentNotifications() throws Exception {
        mockMvc.perform(post(RETRY, id)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(RETRY, id)
                        .header("Authorization", "Bearer " + loginAndGetToken("bob", "Pass123!")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(RETRY, id + 1).header("Authorization", adminHeader))
                .andExpect(status().isNotFound());
        assertUnchanged();

        Notification sent = notificationRepository.findById(id).orElseThrow();
        sent.setStatus(NotificationStatus.SENT);
        notificationRepository.save(sent);
        mockMvc.perform(post(RETRY, id).header("Authorization", adminHeader))
                .andExpect(status().isConflict());
        verifyNoInteractions(publisher);
    }

    @Test
    void rejectsMissingEmail() throws Exception {
        recipient.setEmail(" ");
        appUserRepository.save(recipient);
        assertIneligible("Recipient email address is missing");
    }

    @Test
    void rejectsSelfMention() throws Exception {
        comment.setAuthor(recipient);
        commentRepository.save(comment);
        assertIneligible("Self-mention notification is not allowed");
    }

    @Test
    void rejectsRemovedMention() throws Exception {
        mentionRepository.deleteAll();
        assertIneligible("Mention removed before delivery");
    }

    @Test
    void rejectsDeletedComment() throws Exception {
        comment.setDeleted(true);
        commentRepository.save(comment);
        assertIneligible("Comment deleted before delivery");
    }

    private void assertIneligible(String message) throws Exception {
        mockMvc.perform(post(RETRY, id).header("Authorization", adminHeader))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.message").value(message));
        assertUnchanged();
    }

    private void assertUnchanged() {
        Notification failed = notificationRepository.findById(id).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(failed.getAttempts()).isEqualTo(3);
        assertThat(failed.getLastError()).isEqualTo("SMTP unavailable");
        verifyNoInteractions(publisher);
    }
}
