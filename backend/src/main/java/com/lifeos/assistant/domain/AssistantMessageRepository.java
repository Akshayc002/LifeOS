package com.lifeos.assistant.domain;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantMessageRepository extends JpaRepository<AssistantMessageEntity, UUID> {
    List<AssistantMessageEntity> findByOwnerUserIdAndThreadIdOrderByCreatedAtAsc(UUID ownerUserId, UUID threadId);
}
