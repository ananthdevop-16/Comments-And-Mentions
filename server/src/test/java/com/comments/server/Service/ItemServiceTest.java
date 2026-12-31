package com.comments.server.Service;

import com.comments.server.Repository.ItemRepository;
import com.comments.server.dto.response.ItemResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.enums.ItemType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ItemServiceTest {

    @Mock
    private ItemRepository itemRepository;

    @InjectMocks
    private ItemService itemService;

    @Test
    void getItems_returnsPagedItemsWithCommentCount() {
        ItemResponse item = new ItemResponse(1L, ItemType.TASK, "Invoice #101", 3L);
        when(itemRepository.findAllWithCommentCount(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(item)));

        PageResponse<ItemResponse> result = itemService.getItems(2, 15);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Invoice #101");
        assertThat(result.getContent().get(0).getCommentCount()).isEqualTo(3L);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(itemRepository).findAllWithCommentCount(captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);
    }
}
