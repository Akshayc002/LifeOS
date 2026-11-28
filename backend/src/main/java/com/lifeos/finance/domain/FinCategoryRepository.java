package com.lifeos.finance.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinCategoryRepository extends JpaRepository<FinCategoryEntity, UUID> {
    Optional<FinCategoryEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<FinCategoryEntity> findByOwnerUserIdOrderByKindAscNameAsc(UUID ownerUserId);
    long countByOwnerUserId(UUID ownerUserId);
}
