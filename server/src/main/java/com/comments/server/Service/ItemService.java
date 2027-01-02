package com.comments.server.Service;

import com.comments.server.Entity.Item;
import com.comments.server.Exception.ItemNotFoundException;
import com.comments.server.Repository.CommentRepository;
import com.comments.server.dto.response.ItemResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.Repository.ItemRepository;

import com.comments.server.enums.ItemType;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemService {

    private final ItemRepository itemRepository;
    private final CommentRepository commentRepository;

    public PageResponse<ItemResponse> getItems(
            int page,
            int size
    ) {

        Pageable pageable = PageRequest.of(page, size);

        Page<ItemResponse> result =
                itemRepository.findAllWithCommentCount(pageable);

        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ItemResponse getItemById(ItemType itemType, Long itemId) {

        Item item = itemRepository
                .findByIdAndType(itemId, itemType)
                .orElseThrow(() ->
                        new ItemNotFoundException(itemType, itemId)
                );

        return toResponse(item);
    }

    private ItemResponse toResponse(Item item) {

        long commentCount = commentRepository
                .countByItemTypeAndItemIdAndDeletedFalse(
                        item.getType(),
                        item.getId()
                );

        return new ItemResponse(
                item.getId(),
                item.getType(),
                item.getTitle(),
                commentCount
        );
    }
}