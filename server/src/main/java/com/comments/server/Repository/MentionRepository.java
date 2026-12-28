package com.comments.server.Repository;

import com.comments.server.Entity.Mention;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;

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

    //Remove all mentions of a comment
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

    void deleteByComment_Id(Long commentId);
}
