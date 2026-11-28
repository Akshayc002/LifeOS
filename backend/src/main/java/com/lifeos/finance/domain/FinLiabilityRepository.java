package com.lifeos.finance.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinLiabilityRepository extends JpaRepository<FinLiabilityEntity, UUID> {
    Optional<FinLiabilityEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<FinLiabilityEntity> findByOwnerUserIdOrderByOutstandingBalanceDesc(UUID ownerUserId);
}
