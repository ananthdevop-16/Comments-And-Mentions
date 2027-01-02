package com.comments.server.Repository;

import com.comments.server.Entity.Comment;
import com.comments.server.enums.ItemType;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CommentRepository
        extends JpaRepository<Comment, Long> {

    @Query(
            value = """
            SELECT c
            FROM Comment c
            JOIN FETCH c.author
            WHERE c.itemType = :itemType
            AND c.itemId = :itemId
            AND c.parent IS NULL
            ORDER BY c.lastActivityAt DESC, c.id DESC
            """,
            countQuery = """
            SELECT COUNT(c)
            FROM Comment c
            WHERE c.itemType = :itemType
            AND c.itemId = :itemId
            AND c.parent IS NULL
            """
    )
    Page<Comment> findTopLevelComments(
            @Param("itemType") ItemType itemType,
            @Param("itemId") Long itemId,
            Pageable pageable
    );

    @Query("""
        SELECT c
        FROM Comment c
        JOIN FETCH c.author
        WHERE c.root.id IN :rootIds
        ORDER BY c.createdAt ASC, c.id ASC
        """)
    List<Comment> findAllRepliesByRootIds(
            @Param("rootIds") List<Long> rootIds
    );

    @Query("""
        SELECT c
        FROM Comment c
        JOIN FETCH c.author
        WHERE c.id = :id
        """)
    Optional<Comment> findByIdWithAuthor(
            @Param("id") Long id
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Comment c
        WHERE c.id = :commentId
        """)
    Optional<Comment> findByIdForUpdate(
            @Param("commentId") Long commentId
    );

    long countByItemTypeAndItemIdAndDeletedFalse(
            ItemType itemType,
            Long itemId
    );
}