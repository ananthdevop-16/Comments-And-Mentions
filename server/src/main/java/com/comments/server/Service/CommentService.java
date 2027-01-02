package com.comments.server.Service;

import com.comments.server.Security.CurrentUser;
import com.comments.server.dto.response.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.comments.server.dto.request.CreateCommentRequest;

import com.comments.server.dto.request.UpdateCommentRequest;

import com.comments.server.Exception.CommentAccessDeniedException;
import com.comments.server.Exception.CommentDeletedException;
import com.comments.server.Exception.CommentVersionConflictException;
import com.comments.server.event.NotificationCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;

import java.util.*;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;

import com.comments.server.enums.ItemType;

import com.comments.server.Exception.CommentNotFoundException;
import com.comments.server.Exception.InvalidParentCommentException;
import com.comments.server.Exception.ItemNotFoundException;

import com.comments.server.Repository.AppUserRepository;
import com.comments.server.Repository.CommentRepository;
import com.comments.server.Repository.ItemRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;

    private final ItemRepository itemRepository;

    private final AppUserRepository appUserRepository;

    private final CurrentUser currentUser;

    private final MentionService mentionService;

    private final NotificationService notificationService;

    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public CreateCommentResponse createComment(
            ItemType itemType,
            Long itemId,
            CreateCommentRequest request
    ) {

        // 1. Validate item existence

        validateItem(itemType, itemId);


        // 2. Retrieve authenticated author

        Long userId = currentUser.getUserId();

        AppUser author = appUserRepository.findById(userId)
                .orElseThrow(() ->
                        new InvalidBearerTokenException(
                                "Authenticated user no longer exists"
                        )
                );


        // 3. Initialize comment

        Comment comment = new Comment();

        comment.setItemType(itemType);
        comment.setItemId(itemId);
        comment.setAuthor(author);
        comment.setBody(request.getBody());
        comment.setDeleted(false);


        // 4. Handle reply creation

        if (request.getParentId() != null) {

            Comment parent = findComment(
                    request.getParentId()
            );

            validateParent(parent, itemType, itemId);

            Comment root = parent.getRoot() == null
                    ? parent
                    : parent.getRoot();

            comment.setParent(parent);
            comment.setRoot(root);

            // Update thread activity

            root.setLastActivityAt(
                    LocalDateTime.now(ZoneOffset.UTC) //update the root comment
            );
        }


        // 5. Save comment

        Comment savedComment =
                commentRepository.save(comment);


        List<AppUser> mentionedUsers =
                mentionService.createMentions(savedComment);

        //Create notification records
        List<Long> notificationIds =
                notificationService.createNotifications(
                        savedComment,
                        mentionedUsers
                );

        publishNotificationEvents(notificationIds);
        // Convert mentioned users into response DTOs
        List<MentionResponse> mentions =
                mentionedUsers.stream()
                        .map(this::toMentionResponse)
                        .toList();

        // 6. Build response
        return CreateCommentResponse.builder()
                .id(savedComment.getId())
                .parentId(
                        savedComment.getParent() == null
                                ? null
                                : savedComment.getParent().getId()
                )
                .mentions(mentions)
                .build();
    }

    public PageResponse<CommentResponse> getComments(
            ItemType itemType,
            Long itemId,
            int page,
            int size
    ) {

        // 1. Validate item existence

        validateItem(itemType, itemId);


        // 2. Retrieve paginated top-level comments

        Pageable pageable = PageRequest.of(page, size);

        Page<Comment> rootPage =
                commentRepository.findTopLevelComments(
                        itemType,
                        itemId,
                        pageable
                );


        // 3. Handle empty page

        if (rootPage.isEmpty()) {

            return PageResponse.from(
                    rootPage.map(this::toCommentResponse)
            );
        }


        // 4. Extract root IDs

        List<Long> rootIds = rootPage.getContent()
                .stream()
                .map(Comment::getId)
                .toList();


        // 5. Retrieve all descendants

        List<Comment> replies =
                commentRepository.findAllRepliesByRootIds(
                        rootIds
                );


        // 6. Assemble nested comment trees

        Map<Long, CommentResponse> responseMap =
                buildCommentTree(
                        rootPage.getContent(),
                        replies
                );


        // 7. Convert paginated result

        Page<CommentResponse> responsePage =
                rootPage.map(
                        root -> responseMap.get(root.getId())
                );

        return PageResponse.from(responsePage);
    }

    private void validateItem(
            ItemType itemType,
            Long itemId
    ) {

        if (!itemRepository.existsByIdAndType(
                itemId,
                itemType
        )) {

            throw new ItemNotFoundException(
                    itemType,
                    itemId
            );
        }
    }
    private CommentResponse toCommentResponse(
            Comment comment
    ) {

        AuthorResponse author = new AuthorResponse(
                comment.getAuthor().getId(),
                comment.getAuthor().getDisplayName()
        );

        return CommentResponse.builder()
                .id(comment.getId())
                .parentId(
                        comment.getParent() == null
                                ? null
                                : comment.getParent().getId()
                )
                .author(author)
                .body(
                        comment.isDeleted()
                                ? "[deleted]"
                                : comment.getBody()
                )
                .createdAt(comment.getCreatedAt())
                .editedAt(comment.getEditedAt())
                .deleted(comment.isDeleted())
                .version(comment.getVersion())
                .build();
    }

    private Map<Long, CommentResponse> buildCommentTree(
            List<Comment> roots,
            List<Comment> replies
    ) {

        Map<Long, CommentResponse> responseMap =
                new HashMap<>();


        // 1. Convert root comments into DTOs

        for (Comment root : roots) {

            responseMap.put(
                    root.getId(),
                    toCommentResponse(root)
            );
        }


        // 2. Convert all replies into DTOs

        for (Comment reply : replies) {

            responseMap.put(
                    reply.getId(),
                    toCommentResponse(reply)
            );
        }


        // 3. Connect replies with their parents

        for (Comment reply : replies) {

            Long parentId = reply.getParent().getId();

            CommentResponse parentResponse =
                    responseMap.get(parentId);

            CommentResponse replyResponse =
                    responseMap.get(reply.getId());

            if (parentResponse != null) {

                parentResponse.getReplies()
                        .add(replyResponse);
            }
        }

        return responseMap;
    }

    //to return the entire thread containing that comment, not just the requested comment.
    public CommentResponse getCommentThread(
            Long commentId
    ) {

        // 1. Retrieve requested comment

        Comment requestedComment =
                commentRepository.findByIdWithAuthor(commentId)
                        .orElseThrow(() ->
                                new CommentNotFoundException(commentId)
                        );


        // 2. Identify root comment

        Comment root;

        if (requestedComment.getRoot() == null) {

            root = requestedComment;

        } else {

            Long rootId = requestedComment.getRoot().getId();

            root = commentRepository.findByIdWithAuthor(rootId)
                    .orElseThrow(() ->
                            new CommentNotFoundException(rootId)
                    );
        }


        // 3. Retrieve all descendants

        List<Comment> replies =
                commentRepository.findAllRepliesByRootIds(
                        List.of(root.getId())
                );


        // 4. Assemble the thread

        Map<Long, CommentResponse> responseMap =
                buildCommentTree(
                        List.of(root),
                        replies
                );


        // 5. Return the complete thread

        return responseMap.get(root.getId());
    }

    @Transactional
    public CommentResponse updateComment(
            Long commentId,
            UpdateCommentRequest request
    ) {

        // 1. Retrieve comment

        Comment comment = findCommentForUpdate(commentId);


        // 2. Validate ownership

        validateOwnership(comment);


        // 3. Validate deletion status

        if (comment.isDeleted()) {

            throw new CommentDeletedException(commentId);
        }


        // 4. Validate version

        if (!Objects.equals(
                comment.getVersion(),
                request.getVersion()
        )) {

            throw new CommentVersionConflictException(commentId);
        }


        // 5. Avoid unnecessary updates

        if (Objects.equals(
                comment.getBody(),
                request.getBody()
        )) {

            return toCommentResponse(comment);
        }


        // 6. Update comment

        comment.setBody(request.getBody());

        comment.setEditedAt(
                LocalDateTime.now(ZoneOffset.UTC)
        );


        // 7. Flush changes to database

        commentRepository.flush();

        List<AppUser> newlyMentionedUsers = mentionService.synchronizeMentions(comment);

        // Retrieve all active mentioned user IDs for the particular comment
        Set<Long> activeMentionUserIds =
                mentionService.getMentionedUserIds(commentId);

        // 5. Cancel notifications for removed mentions
        notificationService.cancelRemovedMentionNotifications(
                commentId,
                activeMentionUserIds
        );

        // 8. Create notifications for newly mentioned users
        List<Long> notificationIds =
                notificationService.createNotifications(
                        comment,
                        newlyMentionedUsers
                );

        publishNotificationEvents(notificationIds);

        // 9. Return updated response

        return toCommentResponse(comment);
    }
    private Comment findCommentForUpdate(Long commentId) {

        return commentRepository
                .findByIdForUpdate(commentId)
                .orElseThrow(
                        () -> new CommentNotFoundException(
                                commentId
                        )
                );
    }

    @Transactional
    public void deleteComment(Long commentId) {

        // 1. Retrieve comment

        Comment comment = findCommentForUpdate(commentId);


        // 2. Validate ownership

        validateOwnership(comment);


        // 3. Handle repeated deletion

        if (comment.isDeleted()) {

            return;
        }


        // 4. Soft delete the comment

        comment.setDeleted(true);


        // 5. Flush changes to database

        commentRepository.flush();

        mentionService.removeMentions(commentId);

        // 6. Cancel all pending notifications
        notificationService.cancelCommentNotifications(
                commentId
        );
    }

    private void validateOwnership(Comment comment) {

        Long currentUserId = currentUser.getUserId();

        if (!comment.getAuthor().getId().equals(currentUserId)) {

            throw new CommentAccessDeniedException();
        }
    }
    private Comment findComment(Long commentId) {

        return commentRepository.findById(commentId)
                .orElseThrow(() ->
                        new CommentNotFoundException(commentId)
                );
    }


    private void validateParent(
            Comment parent,
            ItemType itemType,
            Long itemId
    ) {

        if (parent.getItemType() != itemType
                || !parent.getItemId().equals(itemId)) {

            throw new InvalidParentCommentException(
                    "Parent comment must belong to the same item"
            );
        }

        if (parent.isDeleted()) {

            throw new InvalidParentCommentException(
                    "Cannot reply to a deleted comment"
            );
        }
    }

    private void publishNotificationEvents(
            List<Long> notificationIds
    ) {

        for (Long notificationId : notificationIds) {

            eventPublisher.publishEvent(
                    new NotificationCreatedEvent(
                            notificationId
                    )
            );
        }
    }

    private MentionResponse toMentionResponse(AppUser user) {

        return new MentionResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName()
        );
    }

    @Transactional(readOnly = true)
    public CommentResponse getRootThread(
            Long commentId,
            ItemType itemType,
            Long itemId
    ) {

        Comment comment = commentRepository
                .findById(commentId)
                .orElseThrow(() ->
                        new CommentNotFoundException(commentId)
                );

        if (comment.getItemType() != itemType ||
                !comment.getItemId().equals(itemId)) {
            throw new CommentNotFoundException(commentId);
        }

        Comment root = comment;

        while (root.getParent() != null) {
            root = root.getParent();
        }

        return getCommentThread(root.getId());
    }
}