package com.comments.server.Exception;

public class NotificationTemplateNotFoundException
        extends RuntimeException {

    public NotificationTemplateNotFoundException(String name) {

        super(
                "Notification template not found: " + name
        );
    }
}