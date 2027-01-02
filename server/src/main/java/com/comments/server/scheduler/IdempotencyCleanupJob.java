package com.comments.server.scheduler;

import com.comments.server.Repository.IdempotencyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
@Component
@RequiredArgsConstructor
@Slf4j
public class IdempotencyCleanupJob {

    private final IdempotencyRepository idempotencyRepository;

    @Scheduled(
            fixedDelayString = "${idempotency.cleanup.delay-ms:3600000}"
    )
    @Transactional
    public void cleanupExpiredRecords() {

        int deletedCount = idempotencyRepository
                .deleteExpiredRecords(Instant.now());

        log.info(
                "Deleted {} expired idempotency records",
                deletedCount
        );
    }
}