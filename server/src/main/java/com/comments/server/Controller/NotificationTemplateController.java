package com.comments.server.Controller;

import com.comments.server.dto.request.UpdateNotificationTemplateRequest;
import com.comments.server.dto.response.NotificationTemplateResponse;
import com.comments.server.Service.NotificationTemplateService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notification-templates")
@RequiredArgsConstructor
public class NotificationTemplateController {

    private final NotificationTemplateService
            notificationTemplateService;

    @GetMapping("/by-name/{name}")
    public ResponseEntity<NotificationTemplateResponse> getTemplateByName(
            @PathVariable("name") String name
    ) {
        return ResponseEntity.ok(notificationTemplateService.getTemplateByName(name));
    }

    @PutMapping("/by-name/{name}")
    public ResponseEntity<NotificationTemplateResponse> updateTemplateByName(
            @PathVariable("name") String name,
            @Valid @RequestBody UpdateNotificationTemplateRequest request
    ) {
        return ResponseEntity.ok(notificationTemplateService.updateTemplateByName(name, request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationTemplateResponse> getTemplate(
            @PathVariable("id") Long templateId
    ) {

        NotificationTemplateResponse response =
                notificationTemplateService.getTemplate(
                        templateId
                );

        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<NotificationTemplateResponse> updateTemplate(
            @PathVariable("id") Long templateId,
            @Valid @RequestBody UpdateNotificationTemplateRequest request
    ) {

        NotificationTemplateResponse response =
                notificationTemplateService.updateTemplate(
                        templateId,
                        request
                );

        return ResponseEntity.ok(response);
    }
}
