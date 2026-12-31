package com.comments.server.Exception;

import com.comments.server.dto.ErrorResponse;
import com.comments.server.enums.ItemType;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionalHandlerTest {

    private final GlobalExceptionalHandler handler = new GlobalExceptionalHandler();

    @Test
    void handleExceptions_returnsExpectedHttpStatuses() {
        assertThat(handler.handleNotFound(new ItemNotFoundException(ItemType.TASK, 1L)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleNotFound(new CommentNotFoundException(1L)).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(handler.handleVersionConflict(new CommentVersionConflictException(1L)).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.handleOptimisticLocking(
                new ObjectOptimisticLockingFailureException("Comment", 1L)).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(handler.handleInvalidToken(new InvalidBearerTokenException("Invalid")).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(handler.handleBadCredentials(new BadCredentialsException("Bad")).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(handler.handleAccessDenied(new AccessDeniedException("Denied")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(handler.handleInvalidItemType(new InvalidItemTypeException("BAD")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<ErrorResponse> unexpected = handler.handleUnexpectedException(new RuntimeException("Boom"));
        assertThat(unexpected.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
