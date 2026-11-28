package com.lifeos.projects.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<ProjectEntity, UUID> {

    Optional<ProjectEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<ProjectEntity> findByOwnerUserIdOrderByUpdatedAtDesc(UUID ownerUserId);

    long countByOwnerUserIdAndStatus(UUID ownerUserId, ProjectStatus status);
}
