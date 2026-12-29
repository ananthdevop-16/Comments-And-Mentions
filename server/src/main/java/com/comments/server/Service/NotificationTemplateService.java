package com.comments.server.Service;

import com.comments.server.dto.request.UpdateNotificationTemplateRequest;
import com.comments.server.dto.response.NotificationTemplateResponse;
import com.comments.server.Entity.NotificationTemplate;
import com.comments.server.Exception.InvalidTemplateException;
import com.comments.server.Exception.NotificationTemplateNotFoundException;
import com.comments.server.Repository.NotificationTemplateRepository;
import com.comments.server.util.TemplateRenderer;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationTemplateService {

    private final NotificationTemplateRepository
            notificationTemplateRepository;

    private final TemplateRenderer templateRenderer;

    public NotificationTemplateResponse getTemplate(
            Long templateId
    ) {

        NotificationTemplate template =
                findTemplate(templateId);

        return toTemplateResponse(template);
    }

    @Transactional
    public NotificationTemplateResponse updateTemplate(
            Long templateId,
            UpdateNotificationTemplateRequest request
    ) {

        NotificationTemplate template =
                findTemplate(templateId);

        validateTemplate(request);

        template.setSubject(request.getSubject());
        template.setBody(request.getBody());

        return toTemplateResponse(template);
    }

    private void validateTemplate(
            UpdateNotificationTemplateRequest request
    ) {

        templateRenderer.validateTemplate(
                request.getSubject()
        );

        templateRenderer.validateTemplate(
                request.getBody()
        );

        if (request.getSubject().contains("\r")
                || request.getSubject().contains("\n")) {

            throw new InvalidTemplateException(
                    "Email subject must not contain line breaks"
            );
        }
    }

    private NotificationTemplate findTemplate(Long templateId) {

        return notificationTemplateRepository
                .findById(templateId)
                .orElseThrow(
                        () -> new NotificationTemplateNotFoundException(
                                templateId
                        )
                );
    }

    private NotificationTemplateResponse toTemplateResponse(
            NotificationTemplate template
    ) {

        return NotificationTemplateResponse.builder()
                .id(template.getId())
                .name(template.getName())
                .subject(template.getSubject())
                .body(template.getBody())
                .build();
    }
}