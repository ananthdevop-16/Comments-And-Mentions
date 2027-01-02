package com.comments.server.Controller;

import com.comments.server.Security.CurrentUser;
import com.comments.server.Service.IdempotencyService;
import com.comments.server.dto.request.CreateCommentRequest;
import com.comments.server.dto.request.UpdateCommentRequest;
import com.comments.server.dto.response.CommentResponse;
import com.comments.server.dto.response.CreateCommentResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.enums.ItemType;
import com.comments.server.Service.CommentService;
import com.comments.server.Exception.InvalidItemTypeException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    private final IdempotencyService idempotencyService;

    private final CurrentUser currentUser;

    // 1. Create comment
    @PostMapping("/items/{type}/{id}/comments")
    public ResponseEntity<CreateCommentResponse> createComment(

            @PathVariable("type") String type,

            @PathVariable("id")
            @Positive(message = "Item ID must be positive")
            Long itemId,

            @Valid @RequestBody CreateCommentRequest request,

            @RequestHeader("Idempotency-Key") String idempotencyKey

    ) {

//        CreateCommentResponse response =
//                commentService.createComment(
//                        parseItemType(type),
//                        itemId,
//                        request
//                );
        CreateCommentResponse response =
                idempotencyService.execute(
                        currentUser.getUserId(),
                        idempotencyKey,
                        parseItemType(type),
                        itemId,
                        request,
                        () -> commentService.createComment(
                                parseItemType(type),
                                itemId,
                                request
                        )
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // 2. Retrieve paginated comment threads
    @GetMapping("/items/{type}/{id}/comments")
    public ResponseEntity<PageResponse<CommentResponse>> getComments(

            @PathVariable("type") String type,

            @PathVariable("id")
            @Positive(message = "Item ID must be positive")
            Long itemId,

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must not be negative")
            int page,

            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Size must be at least 1")
            @Max(value = 100, message = "Size must not exceed 100")
            int size
    ) {

        return ResponseEntity.ok(
                commentService.getComments(
                        parseItemType(type),
                        itemId,
                        page,
                        size
                )
        );
    }


    // 3. Retrieve entire comment thread

    @GetMapping("/comments/{id}")
    public ResponseEntity<CommentResponse> getCommentThread(

            @PathVariable("id")
            @Positive(message = "Comment ID must be positive")
            Long commentId
    ) {

        return ResponseEntity.ok(
                commentService.getCommentThread(commentId)
        );
    }


    // 4. Update comment

    @PutMapping("/comments/{id}")
    public ResponseEntity<CommentResponse> updateComment(

            @PathVariable("id")
            @Positive(message = "Comment ID must be positive")
            Long commentId,

            @Valid @RequestBody UpdateCommentRequest request
    ) {

        return ResponseEntity.ok(
                commentService.updateComment(
                        commentId,
                        request
                )
        );
    }


    // 5. Delete comment

    @DeleteMapping("/comments/{id}")
    public ResponseEntity<Void> deleteComment(

            @PathVariable("id")
            @Positive(message = "Comment ID must be positive")
            Long commentId
    ) {

        commentService.deleteComment(commentId);

        return ResponseEntity.noContent().build();
    }


    // Convert URL item type into enum

    private ItemType parseItemType(String type) {

        try {

            return ItemType.valueOf(
                    type.toUpperCase(Locale.ROOT)
            );

        } catch (IllegalArgumentException ex) {

            throw new InvalidItemTypeException(type);
        }
    }

    @GetMapping("/comments/{commentId}/root-thread")
    public ResponseEntity<CommentResponse> getRootThread(
            @PathVariable Long commentId,
            @RequestParam String itemType,
            @RequestParam Long itemId
    ) {

        ItemType type = ItemType.valueOf(
                itemType.toUpperCase(Locale.ROOT)
        );

        return ResponseEntity.ok(
                commentService.getRootThread(
                        commentId,
                        type,
                        itemId
                )
        );
    }
}