package com.comments.server.Service;

import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Notification;
import com.comments.server.Repository.MentionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
class NotificationEligibility {

    private final MentionRepository mentionRepository;

    Optional<String> failureReason(Notification notification, Comment comment) {
        if (comment.isDeleted()) {
            return Optional.of("Comment deleted before delivery");
        }

        Long userId = notification.getUser().getId();
        if (comment.getAuthor().getId().equals(userId)) {
            return Optional.of("Self-mention notification is not allowed");
        }

        if (mentionRepository.findMentionForRead(comment.getId(), userId).isEmpty()) {
            return Optional.of("Mention removed before delivery");
        }

        String email = notification.getUser().getEmail();
        if (email == null || email.isBlank()) {
            return Optional.of("Recipient email address is missing");
        }

        return Optional.empty();
    }
}
