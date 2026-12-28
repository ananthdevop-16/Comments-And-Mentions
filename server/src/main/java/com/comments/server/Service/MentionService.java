package com.comments.server.Service;

import com.comments.server.dto.response.MentionResponse;
import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Mention;
import com.comments.server.Repository.AppUserRepository;
import com.comments.server.Repository.MentionRepository;
import com.comments.server.util.MentionParser;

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
public class MentionService {

    private final MentionParser mentionParser;

    private final AppUserRepository appUserRepository;

    private final MentionRepository mentionRepository;

    //Store mentions when creating a comment
    public List<AppUser> createMentions(Comment comment) {

        List<AppUser> users =
                resolveMentionedUsers(comment.getBody());

        if (users.isEmpty()) {

            return List.of();
        }

        List<Mention> mentions = new ArrayList<>();

        for (AppUser user : users) {

            mentions.add(buildMention(comment, user));
        }

        mentionRepository.saveAll(mentions);

        return users;
    }

    //Add new mentions and remove outdated mentions during editing
    public List<AppUser> synchronizeMentions(
            Comment comment
    ) {

        List<AppUser> mentionedUsers =
                resolveMentionedUsers(comment.getBody());

        List<Mention> existingMentions =
                mentionRepository.findAllByCommentId(
                        comment.getId()
                );

        Set<Long> existingUserIds = new HashSet<>();

        for (Mention mention : existingMentions) {

            existingUserIds.add(
                    mention.getUser().getId()
            );
        }

        Set<Long> currentUserIds = new HashSet<>();

        for (AppUser user : mentionedUsers) {

            currentUserIds.add(user.getId());
        }

        List<Mention> removedMentions =
                new ArrayList<>();

        for (Mention mention : existingMentions) {

            if (!currentUserIds.contains(
                    mention.getUser().getId()
            )) {

                removedMentions.add(mention);
            }
        }

        mentionRepository.deleteAll(removedMentions);

        List<Mention> newMentions = new ArrayList<>();

        List<AppUser> newlyMentionedUsers =
                new ArrayList<>();

        for (AppUser user : mentionedUsers) {

            if (!existingUserIds.contains(user.getId())) {

                newMentions.add(
                        buildMention(comment, user)
                );

                newlyMentionedUsers.add(user);
            }
        }

        mentionRepository.saveAll(newMentions);

        return newlyMentionedUsers;
    }

    //Extract usernames and retrieve valid users
    private List<AppUser> resolveMentionedUsers(
            String body
    ) {

        Set<String> usernames =
                mentionParser.extractUsernames(body);

        if (usernames.isEmpty()) {

            return List.of();
        }

        return appUserRepository.findByUsernameIn(
                usernames
        );
    }


    private Mention buildMention(
            Comment comment,
            AppUser user
    ) {

        Mention mention = new Mention();

        mention.setComment(comment);

        mention.setUser(user);

        return mention;
    }

    public void removeMentions(Long commentId) {

        mentionRepository.deleteByComment_Id(commentId);
    }

    public Set<Long> getMentionedUserIds(Long commentId) {

        List<Mention> mentions =
                mentionRepository.findAllByCommentId(commentId);

        Set<Long> userIds = new HashSet<>();

        for (Mention mention : mentions) {

            userIds.add(
                    mention.getUser().getId()
            );
        }

        return userIds;
    }
    //Convert an AppUser entity into a response DTO
    private MentionResponse toMentionResponse(
            AppUser user
    ) {

        return new MentionResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName()
        );
    }
}