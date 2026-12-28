package com.comments.server.Exception;

public class CommentVersionConflictException
        extends RuntimeException {

    public CommentVersionConflictException(Long commentId) {

        super(
                "Comment " + commentId +
                        " has been modified. Refresh and try again."
        );
    }
}