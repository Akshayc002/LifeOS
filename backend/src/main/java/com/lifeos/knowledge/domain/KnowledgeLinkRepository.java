package com.lifeos.knowledge.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeLinkRepository extends JpaRepository<KnowledgeLinkEntity, UUID> {

    Optional<KnowledgeLinkEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    Optional<KnowledgeLinkEntity> findByOwnerUserIdAndSourceItemIdAndTargetTypeAndTargetId(
            UUID ownerUserId,
            UUID sourceItemId,
            KnowledgeLinkTargetType targetType,
            UUID targetId
    );

    List<KnowledgeLinkEntity> findByOwnerUserIdAndSourceItemIdOrderByCreatedAtDesc(UUID ownerUserId, UUID sourceItemId);

    List<KnowledgeLinkEntity> findByOwnerUserIdAndTargetTypeAndTargetIdOrderByCreatedAtDesc(
            UUID ownerUserId,
            KnowledgeLinkTargetType targetType,
            UUID targetId
    );

    void deleteByOwnerUserIdAndSourceItemId(UUID ownerUserId, UUID sourceItemId);

    void deleteByOwnerUserIdAndTargetTypeAndTargetId(
            UUID ownerUserId,
            KnowledgeLinkTargetType targetType,
            UUID targetId
    );
}
