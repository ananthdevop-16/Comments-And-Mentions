package com.comments.server.Repository;


import com.comments.server.Entity.AppUser;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppUserRepository
        extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    List<AppUser> findByUsernameIn(
            Collection<String> usernames
    );

    Page<AppUser>
    findByUsernameContainingIgnoreCaseOrDisplayNameContainingIgnoreCase(
            String username,
            String displayName,
            Pageable pageable
    );

    @Query("""
    SELECT u.username
    FROM AppUser u
    WHERE LOWER(u.username) IN :usernames
    """)
    List<String> findExistingUsernames(
            @Param("usernames") Collection<String> usernames
    );
}