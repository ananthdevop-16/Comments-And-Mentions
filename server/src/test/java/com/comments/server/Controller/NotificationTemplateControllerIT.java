package com.comments.server.Controller;

import com.comments.server.AbstractIntegrationTest;
import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class NotificationTemplateControllerIT extends AbstractIntegrationTest {

    @Test
    void getAndUpdateTemplates_byNameAndId_andValidationAndAuth() throws Exception {
        createUser("admin", "Admin", "admin@example.com", Role.ADMIN, "Pass123!");
        createUser("bob", "Bob", "bob@example.com", Role.USER, "Pass123!");
        NotificationTemplate template = createTemplate(
                "MENTION_EMAIL",
                "Mentioned by {{author}}",
                "Read {{snippet}} at {{link}}"
        );

        String adminToken = loginAndGetToken("admin", "Pass123!");
        String bobToken = loginAndGetToken("bob", "Pass123!");

        // Non-admin -> 403
        mockMvc.perform(get("/api/notification-templates/by-name/MENTION_EMAIL")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isForbidden());

        // Get by name -> 200
        mockMvc.perform(get("/api/notification-templates/by-name/MENTION_EMAIL")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("MENTION_EMAIL"));

        // Get by ID -> 200
        mockMvc.perform(get("/api/notification-templates/{id}", template.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(template.getId()));

        // Update by name -> 200
        mockMvc.perform(put("/api/notification-templates/by-name/MENTION_EMAIL")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "subject", "Updated {{author}}",
                                "body", "New body {{link}}"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("Updated {{author}}"));

        // Update by ID with invalid placeholder -> 400
        mockMvc.perform(put("/api/notification-templates/{id}", template.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "subject", "Bad {{unknown}}",
                                "body", "Body"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Missing template -> 404
        mockMvc.perform(get("/api/notification-templates/99999")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Blank subject -> 400
        mockMvc.perform(put("/api/notification-templates/{id}", template.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "subject", "   ",
                                "body", "Valid body"
                        ))))
                .andExpect(status().isBadRequest());

        // Subject with line break -> 400
        mockMvc.perform(put("/api/notification-templates/{id}", template.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "subject", "Line1\nLine2",
                                "body", "Valid body"
                        ))))
                .andExpect(status().isBadRequest());

        NotificationTemplate reloaded = notificationTemplateRepository.findById(template.getId()).orElseThrow();
        assertThat(reloaded.getSubject()).isEqualTo("Updated {{author}}");
    }
}
