package com.lifeos.capture.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<TagEntity, UUID> {

    Optional<TagEntity> findByOwnerUserIdAndNormalizedName(UUID ownerUserId, String normalizedName);

    List<TagEntity> findByOwnerUserIdOrderByNameAsc(UUID ownerUserId);
}
