package com.comments.server.Service;

import com.comments.server.Entity.AppUser;
import com.comments.server.Entity.Comment;
import com.comments.server.Entity.Item;
import com.comments.server.Entity.Notification;
import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.Exception.InvalidTemplateException;
import com.comments.server.Exception.ItemNotFoundException;
import com.comments.server.Exception.NotificationTemplateNotFoundException;
import com.comments.server.Repository.ItemRepository;
import com.comments.server.Repository.NotificationTemplateRepository;
import com.comments.server.dto.RenderEmail;
import com.comments.server.enums.ItemType;
import com.comments.server.util.TemplateRenderer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailTemplateServiceTest {

    @Mock
    private NotificationTemplateRepository notificationTemplateRepository;

    @Mock
    private ItemRepository itemRepository;

    @Mock
    private TemplateRenderer templateRenderer;

    @InjectMocks
    private EmailTemplateService emailTemplateService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(emailTemplateService, "frontendBaseUrl", "http://localhost:5173");
    }

    @Test
    void getMentionEmailTemplate_found_returnsTemplate() {
        NotificationTemplate template = new NotificationTemplate();
        template.setName("MENTION_EMAIL");
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.of(template));

        assertThat(emailTemplateService.getMentionEmailTemplate()).isSameAs(template);
    }

    @Test
    void getMentionEmailTemplate_missing_throwsNotFound() {
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailTemplateService.getMentionEmailTemplate())
                .isInstanceOf(NotificationTemplateNotFoundException.class);
    }

    @Test
    void renderMentionEmail_validData_returnsRenderedSubjectAndBody() {
        NotificationTemplate template = new NotificationTemplate();
        template.setSubject("Mention by {{author}}");
        template.setBody("{{snippet}} -> {{link}}");
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.of(template));

        AppUser author = new AppUser();
        author.setDisplayName("Alice");

        Comment comment = new Comment();
        comment.setId(55L);
        comment.setItemId(10L);
        comment.setItemType(ItemType.TASK);
        comment.setAuthor(author);
        comment.setBody("Please review this invoice");

        Notification notification = new Notification();
        notification.setComment(comment);

        Item item = new Item();
        item.setId(10L);
        item.setType(ItemType.TASK);
        item.setTitle("INV-10");
        when(itemRepository.findByIdAndType(10L, ItemType.TASK)).thenReturn(Optional.of(item));

        when(templateRenderer.render(eq("Mention by {{author}}"), anyMap())).thenReturn("Mention by Alice");
        when(templateRenderer.render(eq("{{snippet}} -> {{link}}"), anyMap()))
                .thenReturn("Please review this invoice -> http://localhost:5173/items/invoice/10#comment-55");

        RenderEmail result = emailTemplateService.renderMentionEmail(notification);

        assertThat(result.subject()).isEqualTo("Mention by Alice");
        assertThat(result.body()).contains("http://localhost:5173/items/invoice/10#comment-55");
    }

    @Test
    void renderMentionEmail_missingItem_throwsItemNotFoundException() {
        NotificationTemplate template = new NotificationTemplate();
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.of(template));

        Comment comment = new Comment();
        comment.setItemId(99L);
        comment.setItemType(ItemType.TASK);
        Notification notification = new Notification();
        notification.setComment(comment);

        when(itemRepository.findByIdAndType(99L, ItemType.TASK)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emailTemplateService.renderMentionEmail(notification))
                .isInstanceOf(ItemNotFoundException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "Line1\nLine2", "Line1\rLine2"})
    void renderMentionEmail_invalidRenderedSubject_throwsInvalidTemplateException(String badSubject) {
        NotificationTemplate template = new NotificationTemplate();
        template.setSubject("subj");
        template.setBody("body");
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.of(template));

        AppUser author = new AppUser();
        author.setDisplayName("Alice");
        Comment comment = new Comment();
        comment.setId(1L);
        comment.setItemId(2L);
        comment.setItemType(ItemType.TASK);
        comment.setAuthor(author);
        comment.setBody("A".repeat(250));

        Notification notification = new Notification();
        notification.setComment(comment);

        Item item = new Item();
        item.setTitle("INV-2");
        when(itemRepository.findByIdAndType(2L, ItemType.TASK)).thenReturn(Optional.of(item));

        when(templateRenderer.render(eq("subj"), anyMap())).thenReturn(badSubject);
        when(templateRenderer.render(eq("body"), anyMap())).thenReturn("valid body");

        assertThatThrownBy(() -> emailTemplateService.renderMentionEmail(notification))
                .isInstanceOf(InvalidTemplateException.class)
                .hasMessage("Invalid rendered email subject");
    }
}
