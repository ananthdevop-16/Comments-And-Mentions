package com.comments.server.dto.response;

import com.comments.server.enums.ItemType;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ItemResponse {

    private Long id;

    private ItemType type;

    private String title;

    private long commentCount;//Number of comments associated with the item.
}