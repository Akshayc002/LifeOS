package com.lifeos.projects.domain;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdeaRepository extends JpaRepository<IdeaEntity, UUID> {

    Optional<IdeaEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    long countByOwnerUserIdAndStatus(UUID ownerUserId, IdeaStatus status);

    @Query("""
            SELECT i FROM IdeaEntity i
            WHERE i.ownerUserId = :ownerId
              AND (:status IS NULL OR i.status = :status)
            ORDER BY i.updatedAt DESC
            """)
    Page<IdeaEntity> findByOwnerAndOptionalStatus(
            @Param("ownerId") UUID ownerId,
            @Param("status") IdeaStatus status,
            Pageable pageable
    );
}
