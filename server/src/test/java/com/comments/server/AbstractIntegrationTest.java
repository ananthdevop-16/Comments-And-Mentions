package com.comments.server;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Item;
import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.Repository.*;
import com.comments.server.config.TestMailConfig;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

// Only NotificationPipelineIT should consume from the shared broker with a real SMTP sender.
@SpringBootTest(properties = "app.notification.consumer.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMailConfig.class)
public abstract class AbstractIntegrationTest {

    protected static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");
    protected static final RabbitMQContainer RABBITMQ = new RabbitMQContainer("rabbitmq:4.0-management")
            .withStartupTimeout(java.time.Duration.ofMinutes(2));

    private static final Path TEMP_KEY_DIR;
    private static final Path PUBLIC_KEY_FILE;
    private static final Path PRIVATE_KEY_FILE;

    static {
        MYSQL.start();
        RABBITMQ.start();
        try {
            TEMP_KEY_DIR = Files.createTempDirectory("test-jwt-keys-");
            TEMP_KEY_DIR.toFile().deleteOnExit();
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();

            String publicPem = "-----BEGIN PUBLIC KEY-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                            .encodeToString(keyPair.getPublic().getEncoded())
                    + "\n-----END PUBLIC KEY-----\n";
            String privatePem = "-----BEGIN PRIVATE KEY-----\n"
                    + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                            .encodeToString(keyPair.getPrivate().getEncoded())
                    + "\n-----END PRIVATE KEY-----\n";

            PUBLIC_KEY_FILE = Files.writeString(TEMP_KEY_DIR.resolve("public.pem"), publicPem, StandardCharsets.US_ASCII);
            PRIVATE_KEY_FILE = Files.writeString(TEMP_KEY_DIR.resolve("private.pem"), privatePem, StandardCharsets.US_ASCII);
            PUBLIC_KEY_FILE.toFile().deleteOnExit();
            PRIVATE_KEY_FILE.toFile().deleteOnExit();
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @DynamicPropertySource
    static void configureTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.rabbitmq.host", RABBITMQ::getHost);
        registry.add("spring.rabbitmq.port", RABBITMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", RABBITMQ::getAdminUsername);
        registry.add("spring.rabbitmq.password", RABBITMQ::getAdminPassword);
        registry.add("app.jwt.public-key", () -> PUBLIC_KEY_FILE.toUri().toString());
        registry.add("app.jwt.private-key", () -> PRIVATE_KEY_FILE.toUri().toString());
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected AppUserRepository appUserRepository;

    @Autowired
    protected ItemRepository itemRepository;

    @Autowired
    protected CommentRepository commentRepository;

    @Autowired
    protected MentionRepository mentionRepository;

    @Autowired
    protected NotificationRepository notificationRepository;

    @Autowired
    protected NotificationTemplateRepository notificationTemplateRepository;

    @BeforeEach
    void cleanDatabase() {
        notificationRepository.deleteAll();
        mentionRepository.deleteAll();
        commentRepository.deleteAll();
        itemRepository.deleteAll();
        notificationTemplateRepository.deleteAll();
        appUserRepository.deleteAll();
    }

    protected AppUser createUser(String username, String displayName, String email, Role role, String rawPassword) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setDisplayName(displayName);
        user.setEmail(email);
        user.setRole(role);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        return appUserRepository.save(user);
    }

    protected Item createItem(ItemType type, String title) {
        Item item = new Item();
        item.setType(type);
        item.setTitle(title);
        return itemRepository.save(item);
    }

    protected NotificationTemplate createTemplate(String name, String subject, String body) {
        NotificationTemplate template = new NotificationTemplate();
        template.setName(name);
        template.setSubject(subject);
        template.setBody(body);
        return notificationTemplateRepository.save(template);
    }

    protected String loginAndGetToken(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(java.util.Map.of("username", username, "password", password));
        String response = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/login")
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }
}
