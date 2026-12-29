package com.comments.server.Exception;

public class InvalidNotificationFilterException
        extends RuntimeException {

    public InvalidNotificationFilterException(String message) {
        super(message);
    }
}