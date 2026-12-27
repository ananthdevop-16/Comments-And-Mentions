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
        name = "notification_template",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_template_name",
                        columnNames = "name"
                )
        }
)
public class NotificationTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String subject;

    @Column(
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String body;

    public NotificationTemplate(
            String name,
            String subject,
            String body
    ) {
        this.name = name;
        this.subject = subject;
        this.body = body;
    }
}