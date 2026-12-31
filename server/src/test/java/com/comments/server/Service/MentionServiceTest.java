package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Mention;
import com.comments.server.Repository.AppUserRepository;
import com.comments.server.Repository.MentionRepository;
import com.comments.server.util.MentionParser;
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
class MentionServiceTest {

    @Mock
    private MentionParser mentionParser;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private MentionRepository mentionRepository;

    @InjectMocks
    private MentionService mentionService;

    @Test
    void createMentions_noUsernames_returnsEmpty() {
        Comment comment = new Comment();
        comment.setBody("Hello world");
        when(mentionParser.extractUsernames("Hello world")).thenReturn(Set.of());

        List<AppUser> result = mentionService.createMentions(comment);

        assertThat(result).isEmpty();
        verifyNoInteractions(appUserRepository, mentionRepository);
    }

    @Test
    void createMentions_validUsernames_savesMentions() {
        AppUser bob = new AppUser();
        bob.setId(2L);
        bob.setUsername("bob");

        Comment comment = new Comment();
        comment.setBody("Hi @bob");
        when(mentionParser.extractUsernames("Hi @bob")).thenReturn(Set.of("bob"));
        when(appUserRepository.findByUsernameIn(Set.of("bob"))).thenReturn(List.of(bob));

        List<AppUser> result = mentionService.createMentions(comment);

        assertThat(result).containsExactly(bob);
        ArgumentCaptor<List<Mention>> captor = ArgumentCaptor.forClass(List.class);
        verify(mentionRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(1);
        assertThat(captor.getValue().get(0).getUser()).isSameAs(bob);
    }

    @Test
    void synchronizeMentions_addsNewAndDeletesRemoved() {
        AppUser bob = new AppUser();
        bob.setId(2L);
        bob.setUsername("bob");
        AppUser carol = new AppUser();
        carol.setId(3L);
        carol.setUsername("carol");

        Comment comment = new Comment();
        comment.setId(10L);
        comment.setBody("Hi @carol");

        Mention oldMention = new Mention();
        oldMention.setUser(bob);
        when(mentionRepository.findAllByCommentId(10L)).thenReturn(List.of(oldMention));
        when(mentionParser.extractUsernames("Hi @carol")).thenReturn(Set.of("carol"));
        when(appUserRepository.findByUsernameIn(Set.of("carol"))).thenReturn(List.of(carol));

        List<AppUser> newlyMentioned = mentionService.synchronizeMentions(comment);

        assertThat(newlyMentioned).containsExactly(carol);

        ArgumentCaptor<List<Mention>> deletedCaptor = ArgumentCaptor.forClass(List.class);
        verify(mentionRepository).deleteAll(deletedCaptor.capture());
        assertThat(deletedCaptor.getValue()).containsExactly(oldMention);

        ArgumentCaptor<List<Mention>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(mentionRepository).saveAll(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).hasSize(1);
        assertThat(savedCaptor.getValue().get(0).getUser()).isSameAs(carol);
    }
}
