package com.comments.server.Service;

import com.comments.server.Entity.IdempotencyRecord;
import com.comments.server.dto.request.CreateCommentRequest;
import com.comments.server.dto.response.CreateCommentResponse;
import com.comments.server.enums.ItemType;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.function.Supplier;
import com.comments.server.Repository.IdempotencyRepository;

@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private static final Duration EXPIRY =
            Duration.ofHours(24);

    private final IdempotencyRepository idempotencyRepository;

    private final JsonMapper objectMapper;

    @Transactional
    public CreateCommentResponse execute(
            Long userId,
            String idempotencyKey,
            ItemType itemType,
            Long itemId,
            CreateCommentRequest request,
            Supplier<CreateCommentResponse> action
    ) {

        validateKey(idempotencyKey);

        String requestHash = generateHash(
                itemType,
                itemId,
                request
        );

        Instant now = Instant.now();

        idempotencyRepository.reserveKey(
                userId,
                idempotencyKey,
                requestHash,
                now,
                    now.plus(EXPIRY)
        );

        IdempotencyRecord record = idempotencyRepository
                .findForUpdate(userId, idempotencyKey)
                .orElseThrow();

        if (!record.getRequestHash().equals(requestHash)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key already used for a different request"
            );
        }

        // Previously completed request
        if (record.getResponseBody() != null) {

            return objectMapper.treeToValue(
                    record.getResponseBody(),
                    CreateCommentResponse.class
            );
        }

        // New request
        CreateCommentResponse response = action.get();

        record.setResponseBody(
                objectMapper.valueToTree(response)
        );

        record.setResponseStatus(201);

        idempotencyRepository.save(record);

        return response;
    }

    private void validateKey(String key) {

        if (key == null ||
                !key.matches("[a-zA-Z0-9_-]{1,100}")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid idempotency key"
            );
        }
    }

    private String generateHash(
            ItemType itemType,
            Long itemId,
            CreateCommentRequest request
    ) {

        try {

            String json = objectMapper.writeValueAsString(
                    new RequestFingerprint(
                            itemType,
                            itemId,
                            request
                    )
            );

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    json.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "Unable to generate request hash",
                    ex
            );
        }
    }

    private record RequestFingerprint(
            ItemType itemType,
            Long itemId,
            CreateCommentRequest request
    ) {}
}