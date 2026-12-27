package com.comments.server.Entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "mention",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_mention_comment_user",
                        columnNames = {"comment_id", "user_id"}
                )
        }
)
public class Mention {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "comment_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_mention_comment")
    )
    private Comment comment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_mention_user")
    )
    private AppUser user;

    public Mention(Comment comment, AppUser user) {
        this.comment = comment;
        this.user = user;
    }
}