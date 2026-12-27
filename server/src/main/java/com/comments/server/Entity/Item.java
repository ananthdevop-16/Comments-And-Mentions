package com.comments.server.Entity;
import com.comments.server.enums.ItemType;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "item",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_item_type_id",
                        columnNames = {"type", "id"}
                )
        }
)
public class Item {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(
            nullable = false,
            length = 30
    )
    private ItemType type;

    @Column(nullable = false, length = 255)
    private String title;

    public Item(ItemType type, String title) {
        this.type = type;
        this.title = title;
    }
}