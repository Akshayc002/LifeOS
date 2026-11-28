package com.lifeos.capture.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EntityTagRepository extends JpaRepository<EntityTagEntity, UUID> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            DELETE FROM EntityTagEntity et
            WHERE et.ownerUserId = :ownerId
              AND et.entityType = :entityType
              AND et.entityId = :entityId
            """)
    void deleteByOwnerUserIdAndEntityTypeAndEntityId(
            @Param("ownerId") UUID ownerUserId,
            @Param("entityType") String entityType,
            @Param("entityId") UUID entityId
    );

    @Query("""
            SELECT et.entityId, t FROM EntityTagEntity et
            JOIN TagEntity t ON t.id = et.tagId
            WHERE et.ownerUserId = :ownerId
              AND et.entityType = :entityType
              AND et.entityId IN :entityIds
            ORDER BY t.name ASC
            """)
    List<Object[]> findTagsForEntities(
            @Param("ownerId") UUID ownerId,
            @Param("entityType") String entityType,
            @Param("entityIds") Collection<UUID> entityIds
    );
}
