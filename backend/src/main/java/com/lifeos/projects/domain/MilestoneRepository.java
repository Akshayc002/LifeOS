package com.lifeos.projects.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MilestoneRepository extends JpaRepository<MilestoneEntity, UUID> {

    Optional<MilestoneEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<MilestoneEntity> findByOwnerUserIdAndProjectIdOrderBySortOrderAscCreatedAtAsc(UUID ownerUserId, UUID projectId);
}
