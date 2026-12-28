package com.comments.server.Exception;

import com.comments.server.enums.ItemType;

public class ItemNotFoundException extends RuntimeException {

    public ItemNotFoundException(ItemType type, Long id) {

        super("Item not found: " + type + "/" + id);
    }
}