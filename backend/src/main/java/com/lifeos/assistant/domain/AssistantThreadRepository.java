package com.lifeos.assistant.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantThreadRepository extends JpaRepository<AssistantThreadEntity, UUID> {
    Optional<AssistantThreadEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<AssistantThreadEntity> findByOwnerUserIdOrderByUpdatedAtDesc(UUID ownerUserId);
}
