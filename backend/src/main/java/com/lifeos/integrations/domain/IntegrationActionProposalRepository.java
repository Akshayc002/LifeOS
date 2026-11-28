package com.lifeos.integrations.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationActionProposalRepository extends JpaRepository<IntegrationActionProposalEntity, UUID> {
    Optional<IntegrationActionProposalEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<IntegrationActionProposalEntity> findByOwnerUserIdOrderByCreatedAtDesc(UUID ownerUserId);
}
