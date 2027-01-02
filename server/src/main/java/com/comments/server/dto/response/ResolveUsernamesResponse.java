package com.comments.server.dto.response;

import java.util.List;

public record ResolveUsernamesResponse(
        List<String> usernames
) {}