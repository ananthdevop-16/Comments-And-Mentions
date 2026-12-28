package com.comments.server.Exception;

public class CommentNotFoundException extends RuntimeException {
    public CommentNotFoundException(Long commentId) {

        super("Comment not found with ID: " + commentId);
    }
}

