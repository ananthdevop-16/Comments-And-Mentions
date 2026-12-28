package com.comments.server.Exception;

public class CommentDeletedException extends RuntimeException {

    public CommentDeletedException(Long commentId) {

        super(
                "Cannot edit deleted comment with ID: " + commentId
        );
    }
}