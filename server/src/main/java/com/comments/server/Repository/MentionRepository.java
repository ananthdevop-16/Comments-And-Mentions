package com.comments.server.Repository;

import com.comments.server.Entity.Mention;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;
import java.util.Optional;

public interface MentionRepository
        extends JpaRepository<Mention, Long> {

    @Query("""
        SELECT m
        FROM Mention m
        JOIN FETCH m.user
        WHERE m.comment.id = :commentId
        """)
    List<Mention> findByCommentId(
            @Param("commentId") Long commentId
    );

    boolean existsByComment_IdAndUser_Id(
            Long commentId,
            Long userId
    );

    @Query("""
        SELECT m
        FROM Mention m
        JOIN FETCH m.user
        WHERE m.comment.id = :commentId
        """)
    List<Mention> findAllByCommentId(
            @Param("commentId") Long commentId
    );

    void deleteByComment_IdAndUser_Id(
            Long commentId,
            Long userId
    );

    //Remove all mentions of a comment
    void deleteByComment_Id(Long commentId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("""
        SELECT m
        FROM Mention m
        WHERE m.comment.id = :commentId
        AND m.user.id = :userId
        """)
    Optional<Mention> findMentionForRead(
            @Param("commentId") Long commentId,
            @Param("userId") Long userId
    );
}
