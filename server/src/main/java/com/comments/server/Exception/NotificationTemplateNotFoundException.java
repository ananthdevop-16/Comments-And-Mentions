package com.comments.server.Exception;

public class NotificationTemplateNotFoundException
        extends RuntimeException {

    public NotificationTemplateNotFoundException(String name) {

        super("Notification template not found with name: " + name);
    }

    public NotificationTemplateNotFoundException(Long id) {

        super("Notification template not found with ID: " + id);
    }
}