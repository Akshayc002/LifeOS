package com.lifeos.knowledge.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeCollectionRepository extends JpaRepository<KnowledgeCollectionEntity, UUID> {

    Optional<KnowledgeCollectionEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<KnowledgeCollectionEntity> findByOwnerUserIdOrderByNameAsc(UUID ownerUserId);
}
