package com.comments.server.specification;

import com.comments.server.Entity.Notification;
import com.comments.server.enums.NotificationStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public final class NotificationSpecification {

    private NotificationSpecification() {
    }

    public static Specification<Notification> withFilters(
            Long userId,
            NotificationStatus status,
            LocalDateTime from,
            LocalDateTime to
    ) {

        return (root, query, criteriaBuilder) -> {

            List<Predicate> predicates =
                    new ArrayList<>();

            if (userId != null) {

                predicates.add(
                        criteriaBuilder.equal(
                                root.get("user").get("id"),
                                userId
                        )
                );
            }

            if (status != null) {

                predicates.add(
                        criteriaBuilder.equal(
                                root.get("status"),
                                status
                        )
                );
            }

            if (from != null) {

                predicates.add(
                        criteriaBuilder.greaterThanOrEqualTo(
                                root.<LocalDateTime>get("createdAt"),
                                from
                        )
                );
            }

            if (to != null) {

                predicates.add(
                        criteriaBuilder.lessThan(
                                root.<LocalDateTime>get("createdAt"),
                                to
                        )
                );
            }

            return criteriaBuilder.and(
                    predicates.toArray(Predicate[]::new)
            );
        };
    }
}