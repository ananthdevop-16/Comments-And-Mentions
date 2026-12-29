package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;

import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;

import com.comments.server.Repository.NotificationRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;


    public List<Long> createNotifications(
            Comment comment,
            List<AppUser> mentionedUsers
    ) {

        if (mentionedUsers.isEmpty()) {

            return List.of();
        }

        Long authorId = comment.getAuthor().getId();

        // Retrieve existing email notifications
        List<Notification> existingNotifications =
                notificationRepository
                        .findAllByComment_IdAndChannel(
                                comment.getId(),
                                NotificationChannel.EMAIL
                        );

        // Store already notified user IDs
        Set<Long> existingUserIds = new HashSet<>();

        for (Notification notification : existingNotifications) {

            existingUserIds.add(
                    notification.getUser().getId()
            );
        }

        List<Notification> notifications =
                new ArrayList<>();

        for (AppUser user : mentionedUsers) {

            Long userId = user.getId();
            // Skip self-mention notifications
            if (authorId.equals(userId)) {

                continue;
            }

            // Skip existing or duplicate recipients
            if (!existingUserIds.add(userId)) {

                continue;
            }

            Notification notification =
                    buildNotification(comment, user);

            notifications.add(notification);
        }

        //Handle notifications containing self mentions only
        if (notifications.isEmpty()) {

            return List.of();
        }

        List<Notification> savedNotifications =
                notificationRepository.saveAll(notifications);

        return savedNotifications.stream()
                .map(Notification::getId)
                .toList();
    }


    private Notification buildNotification(
            Comment comment,
            AppUser user
    ) {

        Notification notification = new Notification();

        notification.setComment(comment);

        notification.setUser(user);

        notification.setChannel(
                NotificationChannel.EMAIL
        );

        notification.setStatus(
                NotificationStatus.QUEUED
        );

        notification.setAttempts(0);

        return notification;
    }

    //Handle removed mentions
    public void cancelRemovedMentionNotifications(
            Long commentId,
            Set<Long> activeMentionUserIds
    ) {

        List<Notification> queuedNotifications =
                notificationRepository
                        .findAllByCommentIdAndStatusForUpdate(
                                commentId,
                                NotificationStatus.QUEUED
                        );

        for (Notification notification : queuedNotifications) {

            Long userId = notification.getUser().getId();

            if (!activeMentionUserIds.contains(userId)) {

                markAsFailed(
                        notification,
                        "Mention removed before delivery"
                );
            }
        }
    }

    //When a comment is deleted, all its pending notifications become ineligible for delivery.
    public void cancelCommentNotifications(Long commentId) {

        List<Notification> queuedNotifications =
                notificationRepository
                        .findAllByCommentIdAndStatusForUpdate(
                                commentId,
                                NotificationStatus.QUEUED
                        );

        for (Notification notification : queuedNotifications) {

            markAsFailed(
                    notification,
                    "Comment deleted before delivery"
            );
        }
    }

    private void markAsFailed(
            Notification notification,
            String reason
    ) {

        notification.setStatus(
                NotificationStatus.FAILED
        );

        notification.setLastError(reason);
    }
}