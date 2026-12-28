package com.comments.server.Service;

import com.comments.server.dto.response.ItemResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.Repository.ItemRepository;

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

    public PageResponse<ItemResponse> getItems(
            int page,
            int size
    ) {

        Pageable pageable = PageRequest.of(page, size);

        Page<ItemResponse> result =
                itemRepository.findAllWithCommentCount(pageable);

        return PageResponse.from(result);
    }
}