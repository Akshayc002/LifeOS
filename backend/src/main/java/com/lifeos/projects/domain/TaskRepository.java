package com.lifeos.projects.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<TaskEntity, UUID> {

    Optional<TaskEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<TaskEntity> findByOwnerUserIdAndProjectIdOrderByCreatedAtDesc(UUID ownerUserId, UUID projectId);

    @Query("""
            SELECT t FROM TaskEntity t
            WHERE t.ownerUserId = :ownerId
              AND (:projectId IS NULL OR t.projectId = :projectId)
              AND (:status IS NULL OR t.status = :status)
            ORDER BY
              CASE WHEN t.dueAt IS NULL THEN 1 ELSE 0 END,
              t.dueAt ASC,
              t.createdAt DESC
            """)
    List<TaskEntity> searchTasks(
            @Param("ownerId") UUID ownerId,
            @Param("projectId") UUID projectId,
            @Param("status") TaskStatus status
    );
}
