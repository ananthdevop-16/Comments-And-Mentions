package com.comments.server.Controller;

import com.comments.server.AbstractIntegrationTest;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationStatisticsIT extends AbstractIntegrationTest {

    private static final String URL = "/api/notifications/statistics";
    private static final String FROM = "2027-01-01T00:00:00Z";
    private static final String TO = "2027-01-02T00:00:00Z";

    @Autowired
    private JdbcTemplate jdbc;

    private AppUser admin;
    private AppUser bob;
    private String authorization;

    @BeforeEach
    void setUp() throws Exception {
        admin = createUser("admin", "Admin", "admin@example.com", Role.ADMIN, "Pass123!");
        bob = createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        authorization = "Bearer " + loginAndGetToken("admin", "Pass123!");
    }

    @Test
    void requiresAdminAndReturnsZerosForEmptyTable() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + loginAndGetToken("bob", "Pass123!")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(URL).header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0))
                .andExpect(jsonPath("$.statusCounts.QUEUED").value(0))
                .andExpect(jsonPath("$.statusCounts.SENT").value(0))
                .andExpect(jsonPath("$.statusCounts.FAILED").value(0))
                .andExpect(jsonPath("$.sentPercentage").value(0))
                .andExpect(jsonPath("$.failedPercentage").value(0));
    }

    @Test
    void aggregatesBeyondHistoryPageAndAppliesHalfOpenUtcRangePerRecipient() throws Exception {
        Long itemId = createItem(ItemType.TASK, "Task").getId();
        AppUser alice = createUser("alice", "Alice", "alice@example.com", Role.USER, "Pass123!");
        for (int i = 0; i < 21; i++) {
            addNotification(itemId, bob, NotificationStatus.SENT, "2027-01-01 00:00:00");
        }
        addNotification(itemId, bob, NotificationStatus.FAILED, "2027-01-02 00:00:00");
        addNotification(itemId, bob, NotificationStatus.FAILED, "2026-12-31 23:59:59");
        addNotification(itemId, alice, NotificationStatus.QUEUED, "2027-01-01 12:00:00");

        mockMvc.perform(get(URL).header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(24))
                .andExpect(jsonPath("$.statusCounts.SENT").value(21))
                .andExpect(jsonPath("$.statusCounts.FAILED").value(2))
                .andExpect(jsonPath("$.statusCounts.QUEUED").value(1))
                .andExpect(jsonPath("$.sentPercentage").value(87.5))
                .andExpect(jsonPath("$.failedPercentage").value(8.33));

        mockMvc.perform(get(URL).header("Authorization", authorization)
                        .param("userId", bob.getId().toString())
                        .param("from", "2027-01-01T05:30:00+05:30").param("to", TO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(21))
                .andExpect(jsonPath("$.statusCounts.SENT").value(21))
                .andExpect(jsonPath("$.statusCounts.FAILED").value(0))
                .andExpect(jsonPath("$.statusCounts.QUEUED").value(0));

        mockMvc.perform(get(URL).header("Authorization", authorization).param("from", TO))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get(URL).header("Authorization", authorization).param("to", FROM))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCount").value(1));
        mockMvc.perform(get(URL).header("Authorization", authorization)
                        .param("userId", admin.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void invalidFiltersReturnBadRequest() throws Exception {
        mockMvc.perform(get(URL).header("Authorization", authorization).param("userId", "-1"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(get(URL).header("Authorization", authorization)
                        .param("from", TO).param("to", FROM))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(URL).header("Authorization", authorization).param("from", "invalid"))
                .andExpect(status().isBadRequest());
    }

    private void addNotification(Long itemId, AppUser recipient, NotificationStatus status, String createdAt) {
        Comment comment = new Comment();
        comment.setAuthor(admin);
        comment.setItemType(ItemType.TASK);
        comment.setItemId(itemId);
        comment.setBody("Hi @" + recipient.getUsername());
        Notification notification = new Notification(commentRepository.save(comment), recipient);
        notification.setStatus(status);
        Long id = notificationRepository.save(notification).getId();
        // @PrePersist assigns the current time, so set exact filter boundaries after insertion.
        jdbc.update("UPDATE notification SET created_at = ? WHERE id = ?", createdAt, id);
    }
}
