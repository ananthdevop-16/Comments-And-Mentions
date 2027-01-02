package com.comments.server;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Item;
import com.comments.server.Entity.Notification;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.enums.Role;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationPipelineIT {

    private static final GreenMail greenMail;

    static {
        greenMail = new GreenMail(ServerSetupTest.SMTP.dynamicPort())
                .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());
        greenMail.start();
    }

    @AfterAll
    static void stopGreenMail() {
        greenMail.stop();
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        AbstractIntegrationTest.configureTestProperties(registry);
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("spring.mail.port", () -> greenMail.getSmtp().getPort());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private com.comments.server.Repository.AppUserRepository appUserRepository;

    @Autowired
    private com.comments.server.Repository.ItemRepository itemRepository;

    @Autowired
    private com.comments.server.Repository.CommentRepository commentRepository;

    @Autowired
    private com.comments.server.Repository.MentionRepository mentionRepository;

    @Autowired
    private com.comments.server.Repository.NotificationRepository notificationRepository;

    @Autowired
    private com.comments.server.Repository.NotificationTemplateRepository notificationTemplateRepository;

    @BeforeEach
    void setUp() throws Exception {
        notificationRepository.deleteAll();
        mentionRepository.deleteAll();
        commentRepository.deleteAll();
        itemRepository.deleteAll();
        notificationTemplateRepository.deleteAll();
        appUserRepository.deleteAll();
        greenMail.purgeEmailFromAllMailboxes();
    }

    @Test
    void createCommentWithMentions_publishesToRabbitMqAndDeliversEmailViaSmtp() throws Exception {
        AppUser alice = new AppUser();
        alice.setUsername("alice");
        alice.setDisplayName("Alice");
        alice.setEmail("alice@example.com");
        alice.setRole(Role.USER);
        alice.setPasswordHash(passwordEncoder.encode("Pass123!"));
        appUserRepository.save(alice);

        AppUser bob = new AppUser();
        bob.setUsername("bob");
        bob.setDisplayName("Bob");
        bob.setEmail("bob@example.com");
        bob.setRole(Role.USER);
        bob.setPasswordHash(passwordEncoder.encode("Pass123!"));
        appUserRepository.save(bob);

        Item item = new Item();
        item.setType(ItemType.TASK);
        item.setTitle("Quarterly Review");
        item = itemRepository.save(item);

        com.comments.server.Entity.NotificationTemplate template = new com.comments.server.Entity.NotificationTemplate();
        template.setName("MENTION_EMAIL");
        template.setSubject("Mention from {{author}} on {{itemTitle}}");
        template.setBody("{{snippet}} | {{link}}");
        notificationTemplateRepository.save(template);

        String loginResp = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "alice", "password", "Pass123!"))))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(loginResp).get("accessToken").asText();

        // Self-mention @alice + duplicate @bob -> only 1 email to bob@example.com
        mockMvc.perform(post("/api/items/TASK/{id}/comments", item.getId())
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("body", "Hey @bob @alice @bob check this"))))
                .andExpect(status().isCreated());

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> {
            MimeMessage[] messages = greenMail.getReceivedMessages();
            assertThat(messages).hasSize(1);
            assertThat(messages[0].getAllRecipients()[0].toString()).isEqualTo("bob@example.com");
            assertThat(messages[0].getSubject()).isEqualTo("Mention from Alice on Quarterly Review");
            String body = GreenMailUtil.getBody(messages[0]);
            assertThat(body).contains("Hey @bob @alice @bob check this");
            assertThat(body).contains("/items/task/");

            List<Notification> notifications = notificationRepository.findAll();
            assertThat(notifications).hasSize(1);
            assertThat(notifications.get(0).getStatus()).isEqualTo(NotificationStatus.SENT);
        });
    }
}
