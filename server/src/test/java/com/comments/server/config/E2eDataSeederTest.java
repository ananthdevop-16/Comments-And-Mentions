package com.comments.server.config;

import com.comments.server.Config.E2eDataSeeder;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Item;
import com.comments.server.Repository.*;
import com.comments.server.enums.NotificationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class E2eDataSeederTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationTemplateRepository notificationTemplateRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private E2eDataSeeder seeder;

    @Test
    void run_emptyDatabase_seedsUsersItemTemplateAndNotifications() {
        AppUser admin = new AppUser();
        admin.setUsername("admin");
        AppUser bob = new AppUser();
        bob.setUsername("bob");
        Item item = new Item();
        item.setId(1L);

        when(appUserRepository.findByUsername("admin"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(admin));
        when(appUserRepository.findByUsername("bob"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(bob));
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        when(itemRepository.count()).thenReturn(0L);
        when(itemRepository.findAll()).thenReturn(List.of(item));
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.empty());
        when(notificationRepository.findAll()).thenReturn(List.of());
        when(commentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        seeder.run();

        verify(appUserRepository, times(2)).save(any(AppUser.class));
        verify(itemRepository).save(any(Item.class));
        verify(notificationTemplateRepository).save(any());
        verify(commentRepository, times(2)).save(any());
        verify(notificationRepository, times(2)).save(any());
    }

    @Test
    void run_alreadySeeded_skipsDuplicateSeeding() {
        when(appUserRepository.findByUsername("admin")).thenReturn(Optional.of(new AppUser()));
        when(appUserRepository.findByUsername("bob")).thenReturn(Optional.of(new AppUser()));
        when(itemRepository.count()).thenReturn(1L);
        when(notificationTemplateRepository.findByName("MENTION_EMAIL"))
                .thenReturn(Optional.of(new com.comments.server.Entity.NotificationTemplate()));
        com.comments.server.Entity.Notification failed = new com.comments.server.Entity.Notification();
        failed.setStatus(NotificationStatus.FAILED);
        when(notificationRepository.findAll()).thenReturn(List.of(failed));

        seeder.run();

        verify(appUserRepository, never()).save(any());
        verify(itemRepository, never()).save(any());
        verify(notificationTemplateRepository, never()).save(any());
        verify(notificationRepository, never()).save(any());
    }
}
