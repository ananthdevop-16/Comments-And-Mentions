package com.comments.server.Repository;

import com.comments.server.Entity.Notification;
import com.comments.server.dto.NotificationStatusCount;
import com.comments.server.enums.NotificationChannel;
import com.comments.server.enums.NotificationStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository
        extends JpaRepository<Notification, Long>,
        JpaSpecificationExecutor<Notification> {

    @Query("""
        SELECT new com.comments.server.dto.NotificationStatusCount(n.status, COUNT(n))
        FROM Notification n
        WHERE (:userId IS NULL OR n.user.id = :userId)
          AND (:fromTime IS NULL OR n.createdAt >= :fromTime)
          AND (:toTime IS NULL OR n.createdAt < :toTime)
        GROUP BY n.status
        """)
    List<NotificationStatusCount> countByStatusForFilters(
            @Param("userId") Long userId,
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime
    );

    boolean existsByComment_IdAndUser_IdAndChannel(
            Long commentId,
            Long userId,
            NotificationChannel channel
    );

    Optional<Notification>
    findByComment_IdAndUser_IdAndChannel(
            Long commentId,
            Long userId,
            NotificationChannel channel
    );

    List<Notification> findAllByComment_IdAndStatus(
            Long commentId,
            NotificationStatus status
    );

    List<Notification> findAllByComment_Id(
            Long commentId
    );

    List<Notification> findAllByComment_IdAndChannel(
            Long commentId,
            NotificationChannel channel
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.id = :id
        """)
    Optional<Notification> findByIdForUpdate(
            @Param("id") Long id
    );

    //Only notifications with QUEUED status are eligible for recovery and
    //Only notifications that have not been updated recently are selected. Older notifications receive priority
    @Query("""
        SELECT n.id
        FROM Notification n
        WHERE n.status = :status 
        AND n.updatedAt < :cutoff
        ORDER BY n.updatedAt ASC, n.id ASC
        """)
    List<Long> findRecoverableNotificationIds(
            @Param("status") NotificationStatus status,
            @Param("cutoff") LocalDateTime cutoff,
            Pageable pageable
    );

    @Query("""
        SELECT n.comment.id
        FROM Notification n
        WHERE n.id = :notificationId
        """)
    Optional<Long> findCommentIdByNotificationId(
            @Param("notificationId") Long notificationId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.comment.id = :commentId
        AND n.status = :status
        ORDER BY n.id ASC
        """)
    List<Notification> findAllByCommentIdAndStatusForUpdate(
            @Param("commentId") Long commentId,
            @Param("status") NotificationStatus status
    );

    @Override
    @EntityGraph(attributePaths = {"user", "comment"})
    Page<Notification> findAll(
            Specification<Notification> specification,
            Pageable pageable
    );
}
