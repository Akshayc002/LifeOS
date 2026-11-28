package com.lifeos.finance.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinInvestmentRepository extends JpaRepository<FinInvestmentEntity, UUID> {
    Optional<FinInvestmentEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<FinInvestmentEntity> findByOwnerUserIdOrderByCurrentValueDesc(UUID ownerUserId);
}
