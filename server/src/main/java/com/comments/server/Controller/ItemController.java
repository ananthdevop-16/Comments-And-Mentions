package com.comments.server.Controller;

import com.comments.server.dto.response.ItemResponse;
import com.comments.server.dto.response.PageResponse;
import com.comments.server.Service.ItemService;

import com.comments.server.enums.ItemType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;

@RestController
@RequestMapping("/api/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;

    @GetMapping
    public ResponseEntity<PageResponse<ItemResponse>> getItems(

            @RequestParam(defaultValue = "0")
            @Min(value = 0, message = "Page must not be negative")
            int page,

            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "Size must be at least 1")
            @Max(value = 100, message = "Size must not exceed 100")
            int size
    ) {

        PageResponse<ItemResponse> response =
                itemService.getItems(page, size);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{itemType}/{itemId}")
    public ResponseEntity<ItemResponse> getItemById(
            @PathVariable String itemType,
            @PathVariable Long itemId
    ) {

        ItemType type = ItemType.valueOf(
                itemType.toUpperCase(Locale.ROOT)
        );

        return ResponseEntity.ok(
                itemService.getItemById(type, itemId)
        );
    }
}