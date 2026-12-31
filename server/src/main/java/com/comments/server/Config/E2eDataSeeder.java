package com.comments.server.Config;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Item;
import com.comments.server.Entity.Notification;
import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.Repository.AppUserRepository;
import com.comments.server.Repository.CommentRepository;
import com.comments.server.Repository.ItemRepository;
import com.comments.server.Repository.NotificationRepository;
import com.comments.server.Repository.NotificationTemplateRepository;
import com.comments.server.enums.ItemType;
import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;
import com.comments.server.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("e2e")
@RequiredArgsConstructor
public class E2eDataSeeder implements CommandLineRunner {

    private final AppUserRepository appUserRepository;
    private final ItemRepository itemRepository;
    private final CommentRepository commentRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationTemplateRepository notificationTemplateRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (appUserRepository.findByUsername("admin").isEmpty()) {
            AppUser admin = new AppUser();
            admin.setUsername("admin");
            admin.setDisplayName("Admin User");
            admin.setEmail("admin@e2e.local");
            admin.setRole(Role.ADMIN);
            admin.setPasswordHash(passwordEncoder.encode("Admin123!"));
            appUserRepository.save(admin);
        }

        if (appUserRepository.findByUsername("bob").isEmpty()) {
            AppUser bob = new AppUser();
            bob.setUsername("bob");
            bob.setDisplayName("Bob User");
            bob.setEmail("bob@e2e.local");
            bob.setRole(Role.USER);
            bob.setPasswordHash(passwordEncoder.encode("User123!"));
            appUserRepository.save(bob);
        }

        if (itemRepository.count() == 0) {
            Item item = new Item();
            item.setType(ItemType.TASK);
            item.setTitle("E2E Task Alpha");
            itemRepository.save(item);
        }

        if (notificationTemplateRepository.findByName("MENTION_EMAIL").isEmpty()) {
            NotificationTemplate template = new NotificationTemplate();
            template.setName("MENTION_EMAIL");
            template.setSubject("Mention by {{author}} on {{itemTitle}}");
            template.setBody("{{snippet}} | {{link}}");
            notificationTemplateRepository.save(template);
        }

        if (notificationRepository.findAll().stream().noneMatch(n -> n.getStatus() == NotificationStatus.FAILED)) {
            AppUser admin = appUserRepository.findByUsername("admin").orElseThrow();
            AppUser bob = appUserRepository.findByUsername("bob").orElseThrow();
            Item item = itemRepository.findAll().get(0);

            Comment c1 = new Comment();
            c1.setItemType(ItemType.TASK);
            c1.setItemId(item.getId());
            c1.setAuthor(admin);
            c1.setBody("Seeded comment 1 for @bob");
            c1.setDeleted(false);
            c1 = commentRepository.save(c1);

            Comment c2 = new Comment();
            c2.setItemType(ItemType.TASK);
            c2.setItemId(item.getId());
            c2.setAuthor(bob);
            c2.setBody("Seeded comment 2 for @admin");
            c2.setDeleted(false);
            c2 = commentRepository.save(c2);

            Notification n1 = new Notification();
            n1.setComment(c1);
            n1.setUser(bob);
            n1.setChannel(NotificationChannel.EMAIL);
            n1.setStatus(NotificationStatus.SENT);
            n1.setAttempts(1);
            notificationRepository.save(n1);

            Notification n2 = new Notification();
            n2.setComment(c2);
            n2.setUser(admin);
            n2.setChannel(NotificationChannel.EMAIL);
            n2.setStatus(NotificationStatus.FAILED);
            n2.setAttempts(3);
            n2.setLastError("Seeded SMTP failure");
            notificationRepository.save(n2);
        }
    }
}
