package com.lifeos.projects.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectNoteRepository extends JpaRepository<ProjectNoteEntity, UUID> {

    Optional<ProjectNoteEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<ProjectNoteEntity> findByOwnerUserIdAndProjectIdOrderByUpdatedAtDesc(UUID ownerUserId, UUID projectId);
}
