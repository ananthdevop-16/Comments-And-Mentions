package com.comments.server.Repository;


import com.comments.server.Entity.NotificationTemplate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NotificationTemplateRepository
        extends JpaRepository<NotificationTemplate, Long> {

    Optional<NotificationTemplate> findByName(
            String name
    );
}