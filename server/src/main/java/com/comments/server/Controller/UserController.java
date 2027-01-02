package com.comments.server.Controller;

import com.comments.server.dto.request.ResolveUsernamesRequest;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.dto.response.ResolveUsernamesResponse;
import com.comments.server.dto.response.UserResponse;
import com.comments.server.Service.UserService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.comments.server.dto.response.CurrentUserResponse;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;


    @GetMapping
    public ResponseEntity<PageResponse<UserResponse>> searchUsers(

            @RequestParam(defaultValue = "")
            @Size(
                    max = 100,
                    message = "Search query must not exceed 100 characters"
            )
            String q,

            @RequestParam(defaultValue = "0")
            @Min(
                    value = 0,
                    message = "Page must not be negative"
            )
            int page,

            @RequestParam(defaultValue = "20")
            @Min(
                    value = 1,
                    message = "Size must be at least 1"
            )
            @Max(
                    value = 100,
                    message = "Size must not exceed 100"
            )
            int size
    ) {

        return ResponseEntity.ok(
                userService.searchUsers(q, page, size)
        );
    }

    @GetMapping("/me")
    public ResponseEntity<CurrentUserResponse> getCurrentUser() {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(userService.getCurrentUser());
    }

    @PostMapping("/resolve")
    public ResponseEntity<ResolveUsernamesResponse> resolveUsernames(
            @Valid @RequestBody ResolveUsernamesRequest request
    ) {

        return ResponseEntity.ok(
                userService.resolveUsernames(request)
        );
    }
}