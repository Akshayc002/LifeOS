package com.lifeos.capture.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InboxItemRepository extends JpaRepository<InboxItemEntity, UUID> {

    Optional<InboxItemEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    long countByOwnerUserIdAndStatus(UUID ownerUserId, InboxStatus status);

    List<InboxItemEntity> findTop5ByOwnerUserIdAndStatusOrderByCapturedAtDesc(UUID ownerUserId, InboxStatus status);

    List<InboxItemEntity> findByOwnerUserIdAndNormalizedUrlAndIdNotOrderByCapturedAtDesc(
            UUID ownerUserId,
            String normalizedUrl,
            UUID excludeId
    );

    @Query("""
            SELECT i FROM InboxItemEntity i
            WHERE i.ownerUserId = :ownerId
              AND (:status IS NULL OR i.status = :status)
              AND (:captureType IS NULL OR i.captureType = :captureType)
              AND (:tagNormalized IS NULL OR EXISTS (
                  SELECT 1 FROM EntityTagEntity et, TagEntity t
                  WHERE et.tagId = t.id
                    AND et.ownerUserId = :ownerId
                    AND et.entityType = 'INBOX_ITEM'
                    AND et.entityId = i.id
                    AND t.normalizedName = :tagNormalized
              ))
            ORDER BY i.capturedAt DESC
            """)
    Page<InboxItemEntity> searchInbox(
            @Param("ownerId") UUID ownerId,
            @Param("status") InboxStatus status,
            @Param("captureType") CaptureType captureType,
            @Param("tagNormalized") String tagNormalized,
            Pageable pageable
    );
}
