package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Exception.*;
import com.comments.server.Repository.AppUserRepository;
import com.comments.server.Repository.CommentRepository;
import com.comments.server.Repository.ItemRepository;
import com.comments.server.Security.CurrentUser;
import com.comments.server.dto.request.CreateCommentRequest;
import com.comments.server.dto.request.UpdateCommentRequest;
import com.comments.server.dto.response.CommentResponse;
import com.comments.server.dto.response.CreateCommentResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.enums.ItemType;
import com.comments.server.event.NotificationCreatedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private CurrentUser currentUser;

    @Mock
    private MentionService mentionService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private CommentService commentService;

    @Test
    void createComment_itemNotFound_throwsItemNotFoundException() {
        when(itemRepository.existsByIdAndType(1L, ItemType.TASK)).thenReturn(false);

        CreateCommentRequest req = new CreateCommentRequest();
        req.setBody("Hello");

        assertThatThrownBy(() -> commentService.createComment(ItemType.TASK, 1L, req))
                .isInstanceOf(ItemNotFoundException.class);

        verifyNoInteractions(commentRepository, mentionService, notificationService, eventPublisher);
    }

    @Test
    void createComment_topLevelWithMention_savesCommentAndPublishesNotificationEvent() {
        when(itemRepository.existsByIdAndType(1L, ItemType.TASK)).thenReturn(true);
        when(currentUser.getUserId()).thenReturn(10L);

        AppUser author = new AppUser();
        author.setId(10L);
        author.setUsername("alice");
        author.setDisplayName("Alice");
        when(appUserRepository.findById(10L)).thenReturn(Optional.of(author));

        AppUser bob = new AppUser();
        bob.setId(20L);
        bob.setUsername("bob");
        bob.setDisplayName("Bob");

        Comment saved = new Comment();
        saved.setId(100L);
        saved.setItemType(ItemType.TASK);
        saved.setItemId(1L);
        saved.setAuthor(author);
        saved.setBody("Hi @bob");
        saved.setVersion(0L);
        saved.setCreatedAt(LocalDateTime.now());
        when(commentRepository.save(any(Comment.class))).thenReturn(saved);

        when(mentionService.createMentions(saved)).thenReturn(List.of(bob));
        when(notificationService.createNotifications(saved, List.of(bob))).thenReturn(List.of(500L));

        CreateCommentRequest req = new CreateCommentRequest();
        req.setBody("Hi @bob");

        CreateCommentResponse response = commentService.createComment(ItemType.TASK, 1L, req);

        org.mockito.ArgumentCaptor<Comment> commentCaptor = org.mockito.ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(commentCaptor.capture());
        Comment captured = commentCaptor.getValue();
        assertThat(captured.getItemType()).isEqualTo(ItemType.TASK);
        assertThat(captured.getItemId()).isEqualTo(1L);
        assertThat(captured.getAuthor()).isSameAs(author);
        assertThat(captured.getBody()).isEqualTo("Hi @bob");
        assertThat(captured.isDeleted()).isFalse();

        assertThat(response.getId()).isEqualTo(100L);
        assertThat(response.getParentId()).isNull();
        assertThat(response.getMentions()).hasSize(1);
        assertThat(response.getMentions().get(0).getUsername()).isEqualTo("bob");
        verify(eventPublisher).publishEvent(any(NotificationCreatedEvent.class));
    }

    @Test
    void createComment_parentBelongsToDifferentItem_throwsInvalidParentCommentException() {
        when(itemRepository.existsByIdAndType(1L, ItemType.TASK)).thenReturn(true);
        when(currentUser.getUserId()).thenReturn(10L);
        when(appUserRepository.findById(10L)).thenReturn(Optional.of(new AppUser()));

        Comment parent = new Comment();
        parent.setId(50L);
        parent.setItemType(ItemType.TASK);
        parent.setItemId(999L);
        when(commentRepository.findById(50L)).thenReturn(Optional.of(parent));

        CreateCommentRequest req = new CreateCommentRequest();
        req.setBody("Reply");
        req.setParentId(50L);

        assertThatThrownBy(() -> commentService.createComment(ItemType.TASK, 1L, req))
                .isInstanceOf(InvalidParentCommentException.class);

        verify(commentRepository, never()).save(any());
    }

    @Test
    void updateComment_notAuthor_throwsCommentAccessDeniedException() {
        AppUser author = new AppUser();
        author.setId(10L);
        Comment comment = new Comment();
        comment.setId(100L);
        comment.setAuthor(author);
        comment.setDeleted(false);
        comment.setVersion(1L);

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(99L);

        UpdateCommentRequest req = new UpdateCommentRequest();
        req.setBody("Edited");
        req.setVersion(1L);

        assertThatThrownBy(() -> commentService.updateComment(100L, req))
                .isInstanceOf(CommentAccessDeniedException.class);
    }

    @Test
    void updateComment_versionMismatch_throwsCommentVersionConflictException() {
        AppUser author = new AppUser();
        author.setId(10L);
        Comment comment = new Comment();
        comment.setId(100L);
        comment.setAuthor(author);
        comment.setDeleted(false);
        comment.setVersion(2L);

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(10L);

        UpdateCommentRequest req = new UpdateCommentRequest();
        req.setBody("Edited");
        req.setVersion(1L);

        assertThatThrownBy(() -> commentService.updateComment(100L, req))
                .isInstanceOf(CommentVersionConflictException.class);
    }

    @Test
    void updateComment_deletedComment_throwsCommentDeletedException() {
        AppUser author = new AppUser();
        author.setId(10L);
        Comment comment = new Comment();
        comment.setId(100L);
        comment.setAuthor(author);
        comment.setDeleted(true);
        comment.setVersion(1L);

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(10L);

        UpdateCommentRequest req = new UpdateCommentRequest();
        req.setBody("Edited");
        req.setVersion(1L);

        assertThatThrownBy(() -> commentService.updateComment(100L, req))
                .isInstanceOf(CommentDeletedException.class);
    }

    @Test
    void deleteComment_validAuthor_softDeletesAndCancelsNotifications() {
        AppUser author = new AppUser();
        author.setId(10L);
        Comment comment = new Comment();
        comment.setId(100L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(10L);

        commentService.deleteComment(100L);

        assertThat(comment.isDeleted()).isTrue();
        verify(notificationService).cancelCommentNotifications(100L);
    }

    @Test
    void getCommentThread_missing_throwsCommentNotFoundException() {
        when(commentRepository.findByIdWithAuthor(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> commentService.getCommentThread(404L))
                .isInstanceOf(CommentNotFoundException.class);
    }

    @Test
    void getCommentThread_deletedComment_masksBodyAsDeletedPlaceholder() {
        AppUser author = new AppUser();
        author.setId(10L);
        author.setUsername("alice");
        author.setDisplayName("Alice");

        Comment deleted = new Comment();
        deleted.setId(100L);
        deleted.setItemType(ItemType.TASK);
        deleted.setItemId(1L);
        deleted.setAuthor(author);
        deleted.setBody("Secret");
        deleted.setDeleted(true);
        deleted.setVersion(1L);
        deleted.setCreatedAt(LocalDateTime.now());

        when(commentRepository.findByIdWithAuthor(100L)).thenReturn(Optional.of(deleted));

        CommentResponse res = commentService.getCommentThread(100L);

        assertThat(res.isDeleted()).isTrue();
        assertThat(res.getBody()).isEqualTo("[deleted]");
    }

    @Test
    void createComment_replyToRoot_setsParentRootAndUpdatesLastActivity() {
        when(itemRepository.existsByIdAndType(1L, ItemType.TASK)).thenReturn(true);
        when(currentUser.getUserId()).thenReturn(10L);

        AppUser author = new AppUser();
        author.setId(10L);
        author.setUsername("alice");
        author.setDisplayName("Alice");
        when(appUserRepository.findById(10L)).thenReturn(Optional.of(author));

        Comment root = new Comment();
        root.setId(50L);
        root.setItemType(ItemType.TASK);
        root.setItemId(1L);
        root.setDeleted(false);
        when(commentRepository.findById(50L)).thenReturn(Optional.of(root));

        Comment savedReply = new Comment();
        savedReply.setId(101L);
        savedReply.setParent(root);
        savedReply.setRoot(root);
        when(commentRepository.save(any(Comment.class))).thenReturn(savedReply);
        when(mentionService.createMentions(savedReply)).thenReturn(List.of());
        when(notificationService.createNotifications(savedReply, List.of())).thenReturn(List.of());

        CreateCommentRequest req = new CreateCommentRequest();
        req.setBody("Reply body");
        req.setParentId(50L);

        CreateCommentResponse response = commentService.createComment(ItemType.TASK, 1L, req);

        assertThat(response.getId()).isEqualTo(101L);
        assertThat(response.getParentId()).isEqualTo(50L);
        assertThat(root.getLastActivityAt()).isNotNull();

        org.mockito.ArgumentCaptor<Comment> replyCaptor = org.mockito.ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(replyCaptor.capture());
        assertThat(replyCaptor.getValue().getParent()).isSameAs(root);
        assertThat(replyCaptor.getValue().getRoot()).isSameAs(root);
    }

    @Test
    void updateComment_validAuthor_updatesBodySyncsMentionsAndCancelsRemoved() {
        AppUser author = new AppUser();
        author.setId(10L);
        author.setUsername("alice");
        author.setDisplayName("Alice");

        AppUser bob = new AppUser();
        bob.setId(20L);
        bob.setUsername("bob");
        bob.setDisplayName("Bob");

        Comment comment = new Comment();
        comment.setId(100L);
        comment.setItemType(ItemType.TASK);
        comment.setItemId(1L);
        comment.setAuthor(author);
        comment.setBody("Old");
        comment.setDeleted(false);
        comment.setVersion(1L);
        comment.setCreatedAt(LocalDateTime.now());

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(10L);
        when(mentionService.synchronizeMentions(comment)).thenReturn(List.of(bob));
        when(notificationService.createNotifications(comment, List.of(bob))).thenReturn(List.of(501L));

        UpdateCommentRequest req = new UpdateCommentRequest();
        req.setBody("New @bob");
        req.setVersion(1L);

        CommentResponse res = commentService.updateComment(100L, req);

        assertThat(res.getBody()).isEqualTo("New @bob");
        assertThat(comment.getBody()).isEqualTo("New @bob");
        verify(commentRepository).flush();
        verify(notificationService).cancelRemovedMentionNotifications(100L, Set.of());
        verify(eventPublisher).publishEvent(any(NotificationCreatedEvent.class));
    }

    @Test
    void deleteComment_notAuthor_throwsCommentAccessDeniedException() {
        AppUser author = new AppUser();
        author.setId(10L);
        Comment comment = new Comment();
        comment.setId(100L);
        comment.setAuthor(author);
        comment.setDeleted(false);

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(99L);

        assertThatThrownBy(() -> commentService.deleteComment(100L))
                .isInstanceOf(CommentAccessDeniedException.class);
        assertThat(comment.isDeleted()).isFalse();
        verifyNoInteractions(notificationService);
    }

    @Test
    void deleteComment_alreadyDeleted_isIdempotentAndSkipsCancellation() {
        AppUser author = new AppUser();
        author.setId(10L);
        Comment comment = new Comment();
        comment.setId(100L);
        comment.setAuthor(author);
        comment.setDeleted(true);

        when(commentRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(comment));
        when(currentUser.getUserId()).thenReturn(10L);

        commentService.deleteComment(100L);

        assertThat(comment.isDeleted()).isTrue();
        verifyNoInteractions(notificationService);
    }

    @Test
    void getComments_returnsPagedThreadsWithReplies() {
        when(itemRepository.existsByIdAndType(1L, ItemType.TASK)).thenReturn(true);

        AppUser author = new AppUser();
        author.setId(10L);
        author.setUsername("alice");
        author.setDisplayName("Alice");

        Comment root = new Comment();
        root.setId(1L);
        root.setItemType(ItemType.TASK);
        root.setItemId(1L);
        root.setAuthor(author);
        root.setBody("Root");
        root.setDeleted(false);
        root.setVersion(0L);
        root.setCreatedAt(LocalDateTime.now());

        Comment reply = new Comment();
        reply.setId(2L);
        reply.setItemType(ItemType.TASK);
        reply.setItemId(1L);
        reply.setAuthor(author);
        reply.setParent(root);
        reply.setRoot(root);
        reply.setBody("Reply");
        reply.setDeleted(false);
        reply.setVersion(0L);
        reply.setCreatedAt(LocalDateTime.now().plusSeconds(5));

        when(commentRepository.findTopLevelComments(eq(ItemType.TASK), eq(1L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(root)));
        when(commentRepository.findAllRepliesByRootIds(List.of(1L)))
                .thenReturn(List.of(reply));

        PageResponse<CommentResponse> page = commentService.getComments(ItemType.TASK, 1L, 0, 10);

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getId()).isEqualTo(1L);
        assertThat(page.getContent().get(0).getReplies()).hasSize(1);
        assertThat(page.getContent().get(0).getReplies().get(0).getId()).isEqualTo(2L);
    }
}
