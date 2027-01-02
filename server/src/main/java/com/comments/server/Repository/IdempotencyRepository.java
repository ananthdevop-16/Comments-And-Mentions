package com.comments.server.Repository;

import com.comments.server.Entity.IdempotencyRecord;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface IdempotencyRepository
        extends JpaRepository<IdempotencyRecord, Long> {

    @Modifying
    @Query(value = """
        INSERT INTO idempotency_record (
            user_id,
            idempotency_key,
            request_hash,
            created_at,
            expires_at
        )
        VALUES (
            :userId,
            :idempotencyKey,
            :requestHash,
            :createdAt,
            :expiresAt
        )
        ON DUPLICATE KEY UPDATE id = id
        """, nativeQuery = true)
    void reserveKey(
            @Param("userId") Long userId,
            @Param("idempotencyKey") String idempotencyKey,
            @Param("requestHash") String requestHash,
            @Param("createdAt") Instant createdAt,
            @Param("expiresAt") Instant expiresAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT r FROM IdempotencyRecord r
        WHERE r.userId = :userId
        AND r.idempotencyKey = :idempotencyKey
        """)
    Optional<IdempotencyRecord> findForUpdate(
            @Param("userId") Long userId,
            @Param("idempotencyKey") String idempotencyKey
    );

    @Modifying
    @Query("""
    DELETE FROM IdempotencyRecord r
    WHERE r.expiresAt < :now
    """)
    int deleteExpiredRecords(@Param("now") Instant now);
}