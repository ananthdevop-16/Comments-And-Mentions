package com.comments.server.Exception;

public class InvalidItemTypeException extends RuntimeException {
    public InvalidItemTypeException(String type) {

        super("Invalid item type: " + type);
    }
}
