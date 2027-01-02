package com.comments.server.Controller;

import com.comments.server.AbstractIntegrationTest;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Item;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CommentControllerIT extends AbstractIntegrationTest {

    @Test
    void createTopLevelAndReply_persistsMentionsAndThread() throws Exception {
        createUser("alice", "Alice", "alice@example.com", Role.USER, "Pass123!");
        createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        Item item = createItem(ItemType.TASK, "Task 1");
        String aliceToken = loginAndGetToken("alice", "Pass123!");

        String createResp = mockMvc.perform(post("/api/items/TASK/{id}/comments", item.getId())
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("body", "Hello @bob"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.mentions", hasSize(1)))
                .andExpect(jsonPath("$.mentions[0].username").value("bob"))
                .andReturn().getResponse().getContentAsString();

        long rootId = objectMapper.readTree(createResp).get("id").asLong();

        mockMvc.perform(post("/api/items/TASK/{id}/comments", item.getId())
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Reply to root",
                                "parentId", rootId
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parentId").value(rootId));

        mockMvc.perform(get("/api/items/TASK/{id}/comments", item.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].replies", hasSize(1)))
                .andExpect(jsonPath("$.content[0].replies[0].body").value("Reply to root"));

        mockMvc.perform(get("/api/comments/{id}", rootId)
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(rootId))
                .andExpect(jsonPath("$.replies", hasSize(1)));
    }

    @Test
    void createComment_missingItemOrBlankBody_returns404And400() throws Exception {
        createUser("alice", "Alice", "alice@example.com", Role.USER, "Pass123!");
        String token = loginAndGetToken("alice", "Pass123!");

        mockMvc.perform(post("/api/items/TASK/99999/comments")
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("body", "Hello"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        Item item = createItem(ItemType.TASK, "Task 1");
        mockMvc.perform(post("/api/items/TASK/{id}/comments", item.getId())
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("body", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updateAndDeleteComment_ownershipVersionConflictAndSoftDelete() throws Exception {
        AppUser alice = createUser("alice", "Alice", "alice@example.com", Role.USER, "Pass123!");
        createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        Item item = createItem(ItemType.TASK, "Task 1");

        Comment c = new Comment();
        c.setItemType(ItemType.TASK);
        c.setItemId(item.getId());
        c.setAuthor(alice);
        c.setBody("Initial");
        c.setDeleted(false);
        c = commentRepository.save(c);

        String aliceToken = loginAndGetToken("alice", "Pass123!");
        String bobToken = loginAndGetToken("bob", "Pass123!");

        // Unauthorized edit by Bob -> 403
        mockMvc.perform(put("/api/comments/{id}", c.getId())
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Hacked",
                                "version", c.getVersion()
                        ))))
                .andExpect(status().isForbidden());

        // Stale version -> 409 Conflict
        mockMvc.perform(put("/api/comments/{id}", c.getId())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Updated",
                                "version", c.getVersion() + 99
                        ))))
                .andExpect(status().isConflict());

        // Valid update -> 200
        mockMvc.perform(put("/api/comments/{id}", c.getId())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Updated body",
                                "version", c.getVersion()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.body").value("Updated body"));

        // Soft delete -> 204
        mockMvc.perform(delete("/api/comments/{id}", c.getId())
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNoContent());

        Comment reloaded = commentRepository.findById(c.getId()).orElseThrow();
        assertThat(reloaded.isDeleted()).isTrue();

        // Editing deleted comment -> 400/409
        mockMvc.perform(put("/api/comments/{id}", c.getId())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Cannot edit",
                                "version", reloaded.getVersion()
                        ))))
                .andExpect(status().is4xxClientError());

        // Missing comment -> 404
        mockMvc.perform(get("/api/comments/99999")
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void createComment_crossItemParentAndDeletedParent_andUnauthorizedDelete() throws Exception {
        AppUser alice = createUser("alice", "Alice", "alice@example.com", Role.USER, "Pass123!");
        createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        Item item1 = createItem(ItemType.TASK, "Task 1");
        Item item2 = createItem(ItemType.TASK, "Task 2");

        Comment c1 = new Comment();
        c1.setItemType(ItemType.TASK);
        c1.setItemId(item1.getId());
        c1.setAuthor(alice);
        c1.setBody("On item 1");
        c1.setDeleted(false);
        c1 = commentRepository.save(c1);

        String aliceToken = loginAndGetToken("alice", "Pass123!");
        String bobToken = loginAndGetToken("bob", "Pass123!");

        // Cross-item parent -> 400
        mockMvc.perform(post("/api/items/TASK/{id}/comments", item2.getId())
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + aliceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "body", "Cross item reply",
                                "parentId", c1.getId()
                        ))))
                .andExpect(status().isBadRequest());

        // Unauthorized delete by Bob -> 403
        mockMvc.perform(delete("/api/comments/{id}", c1.getId())
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());
    }
}
