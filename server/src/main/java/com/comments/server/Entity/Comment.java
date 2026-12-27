package com.comments.server.Entity;

import com.comments.server.enums.ItemType;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "comment",
        indexes = {
                @Index(
                        name = "idx_comment_item_activity",
                        columnList = "item_type, item_id, parent_id, last_activity_at"
                ),
                @Index(
                        name = "idx_comment_root_created",
                        columnList = "root_id, created_at"
                )
        }
)
public class Comment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "item_type",
            nullable = false,
            length = 30
    )
    private ItemType itemType;

    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "parent_id",
            foreignKey = @ForeignKey(name = "fk_comment_parent")
    )
    private Comment parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "root_id",
            foreignKey = @ForeignKey(name = "fk_comment_root")
    )
    private Comment root;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "author_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_comment_author")
    )
    private AppUser author;

    @Column(nullable = false, length = 5000)
    private String body;

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    @Column(name = "edited_at")
    private LocalDateTime editedAt;

    @Column(nullable = false)
    private boolean deleted = false;

    @Column(name = "last_activity_at", nullable = false)
    private LocalDateTime lastActivityAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        if (createdAt == null) {
            createdAt = now;
        }

        if (lastActivityAt == null) {
            lastActivityAt = createdAt;
        }
    }
}