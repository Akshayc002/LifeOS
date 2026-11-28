package com.lifeos.finance.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinRecurringRuleRepository extends JpaRepository<FinRecurringRuleEntity, UUID> {
    Optional<FinRecurringRuleEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<FinRecurringRuleEntity> findByOwnerUserIdOrderByNextRunDateAsc(UUID ownerUserId);
}
