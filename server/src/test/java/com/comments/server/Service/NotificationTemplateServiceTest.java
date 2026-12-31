package com.comments.server.Service;

import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.Exception.InvalidTemplateException;
import com.comments.server.Exception.NotificationTemplateNotFoundException;
import com.comments.server.Repository.NotificationTemplateRepository;
import com.comments.server.dto.request.UpdateNotificationTemplateRequest;
import com.comments.server.dto.response.NotificationTemplateResponse;
import com.comments.server.util.TemplateRenderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationTemplateServiceTest {

    @Mock
    private NotificationTemplateRepository notificationTemplateRepository;

    @Mock
    private TemplateRenderer templateRenderer;

    @InjectMocks
    private NotificationTemplateService service;

    @Test
    void getTemplateByName_found_returnsResponse() {
        NotificationTemplate template = new NotificationTemplate();
        template.setId(1L);
        template.setName("MENTION_EMAIL");
        template.setSubject("Subj");
        template.setBody("Body");
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.of(template));

        NotificationTemplateResponse res = service.getTemplateByName("MENTION_EMAIL");

        assertThat(res.getId()).isEqualTo(1L);
        assertThat(res.getName()).isEqualTo("MENTION_EMAIL");
        assertThat(res.getSubject()).isEqualTo("Subj");
        assertThat(res.getBody()).isEqualTo("Body");
    }

    @Test
    void getTemplateByName_missing_throwsNotFound() {
        when(notificationTemplateRepository.findByName("UNKNOWN")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTemplateByName("UNKNOWN"))
                .isInstanceOf(NotificationTemplateNotFoundException.class);
    }

    @Test
    void getTemplate_found_returnsResponse() {
        NotificationTemplate template = new NotificationTemplate();
        template.setId(5L);
        template.setName("MENTION_EMAIL");
        template.setSubject("S");
        template.setBody("B");
        when(notificationTemplateRepository.findById(5L)).thenReturn(Optional.of(template));

        NotificationTemplateResponse res = service.getTemplate(5L);
        assertThat(res.getId()).isEqualTo(5L);
    }

    @Test
    void getTemplate_missing_throwsNotFound() {
        when(notificationTemplateRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTemplate(5L))
                .isInstanceOf(NotificationTemplateNotFoundException.class);
    }

    @Test
    void updateTemplateByName_valid_updatesEntityAndReturnsResponse() {
        NotificationTemplate template = new NotificationTemplate();
        template.setId(1L);
        template.setName("MENTION_EMAIL");
        when(notificationTemplateRepository.findByName("MENTION_EMAIL")).thenReturn(Optional.of(template));

        UpdateNotificationTemplateRequest req = new UpdateNotificationTemplateRequest();
        req.setSubject("New Subject");
        req.setBody("New Body");

        NotificationTemplateResponse res = service.updateTemplateByName("MENTION_EMAIL", req);

        verify(templateRenderer).validateTemplate("New Subject");
        verify(templateRenderer).validateTemplate("New Body");
        assertThat(template.getSubject()).isEqualTo("New Subject");
        assertThat(template.getBody()).isEqualTo("New Body");
        assertThat(res.getSubject()).isEqualTo("New Subject");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Line1\nLine2", "Line1\rLine2"})
    void updateTemplate_subjectWithLineBreak_throwsInvalidTemplateException(String badSubject) {
        NotificationTemplate template = new NotificationTemplate();
        template.setId(1L);
        template.setSubject("Old");
        when(notificationTemplateRepository.findById(1L)).thenReturn(Optional.of(template));

        UpdateNotificationTemplateRequest req = new UpdateNotificationTemplateRequest();
        req.setSubject(badSubject);
        req.setBody("Body");

        assertThatThrownBy(() -> service.updateTemplate(1L, req))
                .isInstanceOf(InvalidTemplateException.class)
                .hasMessage("Email subject must not contain line breaks");

        assertThat(template.getSubject()).isEqualTo("Old");
    }
}
