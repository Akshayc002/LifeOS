package com.lifeos.finance.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinBudgetRepository extends JpaRepository<FinBudgetEntity, UUID> {
    Optional<FinBudgetEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    Optional<FinBudgetEntity> findByOwnerUserIdAndCategoryIdAndYearMonth(UUID ownerUserId, UUID categoryId, String yearMonth);
    List<FinBudgetEntity> findByOwnerUserIdAndYearMonthOrderByCreatedAtAsc(UUID ownerUserId, String yearMonth);
}
