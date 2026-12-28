package com.comments.server.Exception;

import org.springframework.security.access.AccessDeniedException;

public class CommentAccessDeniedException extends AccessDeniedException {
    public CommentAccessDeniedException() {

        super("You can only modify your own comments");
    }
}
