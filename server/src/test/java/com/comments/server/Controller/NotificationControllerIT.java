package com.comments.server.Controller;

import com.comments.server.AbstractIntegrationTest;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Item;
import com.comments.server.Entity.Notification;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationControllerIT extends AbstractIntegrationTest {

    @Test
    void getNotifications_filtersByUserIdAndStatus_andRejectsNonAdmin() throws Exception {
        AppUser admin = createUser("admin", "Admin", "admin@example.com", Role.ADMIN, "Pass123!");
        AppUser bob = createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        Item item = createItem(ItemType.TASK, "Task 1");

        Comment c = new Comment();
        c.setItemType(ItemType.TASK);
        c.setItemId(item.getId());
        c.setAuthor(admin);
        c.setBody("Hi @bob");
        c.setDeleted(false);
        c = commentRepository.save(c);

        Notification n1 = new Notification();
        n1.setComment(c);
        n1.setUser(bob);
        n1.setChannel(NotificationChannel.EMAIL);
        n1.setStatus(NotificationStatus.SENT);
        n1.setAttempts(1);
        notificationRepository.save(n1);

        Comment c2 = new Comment();
        c2.setItemType(ItemType.TASK);
        c2.setItemId(item.getId());
        c2.setAuthor(admin);
        c2.setBody("Second @bob");
        c2.setDeleted(false);
        c2 = commentRepository.save(c2);

        Notification n2 = new Notification();
        n2.setComment(c2);
        n2.setUser(bob);
        n2.setChannel(NotificationChannel.EMAIL);
        n2.setStatus(NotificationStatus.FAILED);
        n2.setAttempts(3);
        notificationRepository.save(n2);

        String adminToken = loginAndGetToken("admin", "Pass123!");
        String bobToken = loginAndGetToken("bob", "Pass123!");

        // Non-admin -> 403
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Admin with status filter -> 200
        mockMvc.perform(get("/api/notifications")
                        .param("userId", bob.getId().toString())
                        .param("status", "SENT")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].status").value("SENT"));

        // Invalid filter (userId <= 0) -> 400
        mockMvc.perform(get("/api/notifications")
                        .param("userId", "0")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Invalid date range (from >= to) -> 400
        mockMvc.perform(get("/api/notifications")
                        .param("from", "2026-01-02T00:00:00Z")
                        .param("to", "2026-01-01T00:00:00Z")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Valid date range + empty result -> 200
        mockMvc.perform(get("/api/notifications")
                        .param("from", "2020-01-01T00:00:00Z")
                        .param("to", "2020-01-02T00:00:00Z")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }
}
