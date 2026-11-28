package com.lifeos.knowledge.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeItemRepository extends JpaRepository<KnowledgeItemEntity, UUID> {

    Optional<KnowledgeItemEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<KnowledgeItemEntity> findByOwnerUserIdOrderByUpdatedAtDesc(UUID ownerUserId);

    List<KnowledgeItemEntity> findTop5ByOwnerUserIdOrderByUpdatedAtDesc(UUID ownerUserId);

    long countByOwnerUserIdAndCollectionId(UUID ownerUserId, UUID collectionId);

    @Query("""
            SELECT k FROM KnowledgeItemEntity k
            WHERE k.ownerUserId = :ownerId
              AND (:collectionId IS NULL OR k.collectionId = :collectionId)
              AND (:itemType IS NULL OR k.itemType = :itemType)
              AND (:extractionStatus IS NULL OR k.extractionStatus = :extractionStatus)
              AND (:tagNormalized IS NULL OR EXISTS (
                  SELECT 1 FROM EntityTagEntity et, TagEntity t
                  WHERE et.tagId = t.id
                    AND et.ownerUserId = :ownerId
                    AND et.entityType = 'KNOWLEDGE_ITEM'
                    AND et.entityId = k.id
                    AND t.normalizedName = :tagNormalized
              ))
            ORDER BY k.updatedAt DESC
            """)
    List<KnowledgeItemEntity> filterItems(
            @Param("ownerId") UUID ownerId,
            @Param("collectionId") UUID collectionId,
            @Param("itemType") KnowledgeItemType itemType,
            @Param("extractionStatus") ExtractionStatus extractionStatus,
            @Param("tagNormalized") String tagNormalized
    );
}
