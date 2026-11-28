package com.lifeos.assistant.domain;

import com.lifeos.assistant.domain.AssistantEnums.AssistantProposalStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantProposalRepository extends JpaRepository<AssistantProposalEntity, UUID> {
    Optional<AssistantProposalEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<AssistantProposalEntity> findByOwnerUserIdAndThreadIdOrderByCreatedAtAsc(UUID ownerUserId, UUID threadId);
    Optional<AssistantProposalEntity> findFirstByOwnerUserIdAndThreadIdAndStatusOrderByCreatedAtDesc(
            UUID ownerUserId, UUID threadId, AssistantProposalStatus status);
}
