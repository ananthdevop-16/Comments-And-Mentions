package com.comments.server.Repository;

import com.comments.server.Entity.Item;
import com.comments.server.dto.response.ItemResponse;
import com.comments.server.enums.ItemType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Long> {
    Optional<Item> findByTypeAndId(ItemType type, Long id);

    @Query(
            value = """
        SELECT new com.comments.server.dto.response.ItemResponse(
            i.id,
            i.type,
            i.title,
            COUNT(c.id) 
        )
        FROM Item i
        LEFT JOIN Comment c
            ON c.itemId = i.id
            AND c.itemType = i.type
            AND c.deleted = false
        GROUP BY i.id, i.type, i.title
        ORDER BY i.id ASC
        """,
            countQuery = """
        SELECT COUNT(i)
        FROM Item i
        """
    )
    Page<ItemResponse> findAllWithCommentCount(Pageable pageable);

    boolean existsByIdAndType(Long itemId, ItemType itemType);
}
