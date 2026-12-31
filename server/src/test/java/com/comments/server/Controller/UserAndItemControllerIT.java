package com.comments.server.Controller;

import com.comments.server.AbstractIntegrationTest;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Item;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserAndItemControllerIT extends AbstractIntegrationTest {

    @Test
    void getUsersMe_validJwt_returnsCurrentUser() throws Exception {
        createUser("alice", "Alice Smith", "alice@example.com", Role.ADMIN, "Pass123!");
        String token = loginAndGetToken("alice", "Pass123!");

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.displayName").value("Alice Smith"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void getUsersMe_missingOrInvalidJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void getUsers_searchAndPagination_returnsMatchingUsers() throws Exception {
        createUser("alice", "Alice Smith", "alice@example.com", Role.USER, "Pass123!");
        createUser("bob", "Bob Builder", "bob@example.com", Role.USER, "Pass123!");
        String token = loginAndGetToken("alice", "Pass123!");

        mockMvc.perform(get("/api/users")
                        .param("q", "bob")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].username").value("bob"));
    }

    @Test
    void getUsers_emptySearchResult_returnsEmptyPage() throws Exception {
        createUser("alice", "Alice Smith", "alice@example.com", Role.USER, "Pass123!");
        String token = loginAndGetToken("alice", "Pass123!");

        mockMvc.perform(get("/api/users")
                        .param("q", "zzzzz")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void getItems_returnsItemsWithAccurateCommentCount() throws Exception {
        AppUser alice = createUser("alice", "Alice", "alice@example.com", Role.USER, "Pass123!");
        Item item = createItem(ItemType.TASK, "Task Alpha");

        Comment c = new Comment();
        c.setItemType(ItemType.TASK);
        c.setItemId(item.getId());
        c.setAuthor(alice);
        c.setBody("First comment");
        c.setDeleted(false);
        commentRepository.save(c);

        String token = loginAndGetToken("alice", "Pass123!");

        mockMvc.perform(get("/api/items")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].title").value("Task Alpha"))
                .andExpect(jsonPath("$.content[0].commentCount").value(1));
    }
}
