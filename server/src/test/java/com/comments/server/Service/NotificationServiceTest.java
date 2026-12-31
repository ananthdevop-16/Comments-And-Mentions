package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;
import com.comments.server.Repository.NotificationRepository;
import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void createNotifications_emptyMentions_returnsEmptyAndSkipsRepo() {
        Comment comment = new Comment();
        List<Long> ids = notificationService.createNotifications(comment, List.of());

        assertThat(ids).isEmpty();
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void createNotifications_skipsSelfMentionAndExistingAndDuplicateRecipients() {
        AppUser author = new AppUser();
        author.setId(1L);
        AppUser bob = new AppUser();
        bob.setId(2L);
        AppUser carol = new AppUser();
        carol.setId(3L);

        Comment comment = new Comment();
        comment.setId(10L);
        comment.setAuthor(author);

        Notification existingForBob = new Notification();
        existingForBob.setUser(bob);
        when(notificationRepository.findAllByComment_IdAndChannel(10L, NotificationChannel.EMAIL))
                .thenReturn(List.of(existingForBob));

        Notification savedCarol = new Notification();
        savedCarol.setId(500L);
        when(notificationRepository.saveAll(anyList())).thenReturn(List.of(savedCarol));

        List<Long> result = notificationService.createNotifications(comment, List.of(author, bob, carol, carol));

        assertThat(result).containsExactly(500L);

        ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
        verify(notificationRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).getUser().getId()).isEqualTo(3L);
        assertThat(captor.getValue().get(0).getStatus()).isEqualTo(NotificationStatus.QUEUED);
    }

    @Test
    void cancelRemovedMentionNotifications_marksRemovedAsFailed() {
        AppUser bob = new AppUser();
        bob.setId(2L);
        AppUser carol = new AppUser();
        carol.setId(3L);

        Notification nBob = new Notification();
        nBob.setUser(bob);
        nBob.setStatus(NotificationStatus.QUEUED);

        Notification nCarol = new Notification();
        nCarol.setUser(carol);
        nCarol.setStatus(NotificationStatus.QUEUED);

        when(notificationRepository.findAllByCommentIdAndStatusForUpdate(10L, NotificationStatus.QUEUED))
                .thenReturn(List.of(nBob, nCarol));

        notificationService.cancelRemovedMentionNotifications(10L, Set.of(2L));

        assertThat(nBob.getStatus()).isEqualTo(NotificationStatus.QUEUED);
        assertThat(nCarol.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(nCarol.getLastError()).isEqualTo("Mention removed before delivery");
    }
}
