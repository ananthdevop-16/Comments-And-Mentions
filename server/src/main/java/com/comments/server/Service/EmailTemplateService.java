package com.comments.server.Service;

import com.comments.server.dto.RenderEmail;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Item;
import com.comments.server.Entity.Notification;
import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.Exception.InvalidTemplateException;
import com.comments.server.Exception.ItemNotFoundException;
import com.comments.server.Exception.NotificationTemplateNotFoundException;
import com.comments.server.Repository.ItemRepository;
import com.comments.server.Repository.NotificationTemplateRepository;
import com.comments.server.util.TemplateRenderer;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(
        readOnly = true,
        noRollbackFor = {
                NotificationTemplateNotFoundException.class,
                InvalidTemplateException.class,
                ItemNotFoundException.class
        }
)
public class EmailTemplateService {

    private static final String MENTION_EMAIL_TEMPLATE =
            "MENTION_EMAIL";

    private static final int MAX_SNIPPET_LENGTH = 200;

    private final NotificationTemplateRepository
            notificationTemplateRepository;

    private final ItemRepository itemRepository;

    private final TemplateRenderer templateRenderer;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;


    public NotificationTemplate getMentionEmailTemplate() {

        return notificationTemplateRepository
                .findByName(MENTION_EMAIL_TEMPLATE)
                .orElseThrow(
                        () -> new NotificationTemplateNotFoundException(
                                MENTION_EMAIL_TEMPLATE
                        )
                );
    }


    public RenderEmail renderMentionEmail(
            Notification notification
    ) {

        NotificationTemplate template =
                getMentionEmailTemplate();

        Comment comment = notification.getComment();

        Item item = itemRepository
                .findByIdAndType(
                        comment.getItemId(),
                        comment.getItemType()
                )
                .orElseThrow(
                        () -> new ItemNotFoundException(
                                comment.getItemType(),
                                comment.getItemId()
                        )
                );

        Map<String, String> values = Map.of(
                "author",
                comment.getAuthor().getDisplayName(),

                "itemTitle",
                item.getTitle(),

                "snippet",
                buildSnippet(comment.getBody()),

                "link",
                buildCommentLink(comment)
        );

        String subject = templateRenderer.render(
                template.getSubject(),
                values
        );

        String body = templateRenderer.render(
                template.getBody(),
                values
        );

        if (subject.isBlank()
                || subject.contains("\r")
                || subject.contains("\n")) {

            throw new InvalidTemplateException(
                    "Invalid rendered email subject"
            );
        }

        return new RenderEmail(subject, body);
    }

    //Our comments can contain up to 5,000 characters. We do not necessarily want to include the entire comment in an email.
    private String buildSnippet(String body) {

        String normalizedBody = body
                .replaceAll("\\s+", " ")
                .trim();

        int codePointCount = normalizedBody.codePointCount(
                0,
                normalizedBody.length()
        );

        if (codePointCount <= MAX_SNIPPET_LENGTH) {
            return normalizedBody;
        }

        int endIndex = normalizedBody.offsetByCodePoints(
                0,
                MAX_SNIPPET_LENGTH - 3
        );

        return normalizedBody.substring(0, endIndex) + "...";
    }


    private String buildCommentLink(Comment comment) {

        return UriComponentsBuilder
                .fromUriString(frontendBaseUrl)
                .pathSegment(
                        "items",
                        comment.getItemType()
                                .name()
                                .toLowerCase(Locale.ROOT),
                        comment.getItemId().toString()
                )
                .queryParam(
                        "commentId",
                        comment.getId()
                )
                .build()
                .encode()
                .toUriString();
    }
}