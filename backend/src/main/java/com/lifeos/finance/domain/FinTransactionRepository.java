package com.lifeos.finance.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FinTransactionRepository extends JpaRepository<FinTransactionEntity, UUID> {

    Optional<FinTransactionEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);

    List<FinTransactionEntity> findByOwnerUserIdOrderByTxnDateDescCreatedAtDesc(UUID ownerUserId);

    boolean existsByOwnerUserIdAndImportRowHash(UUID ownerUserId, String importRowHash);

    List<FinTransactionEntity> findByOwnerUserIdAndTxnDateBetween(UUID ownerUserId, LocalDate start, LocalDate end);

    @Query("""
            SELECT t FROM FinTransactionEntity t
            WHERE t.ownerUserId = :ownerId
              AND (:accountId IS NULL OR t.accountId = :accountId OR t.transferAccountId = :accountId)
              AND (:direction IS NULL OR t.direction = :direction)
              AND (CAST(:startDate AS date) IS NULL OR t.txnDate >= :startDate)
              AND (CAST(:endDate AS date) IS NULL OR t.txnDate <= :endDate)
            ORDER BY t.txnDate DESC, t.createdAt DESC
            """)
    List<FinTransactionEntity> filterTransactions(
            @Param("ownerId") UUID ownerId,
            @Param("accountId") UUID accountId,
            @Param("direction") TransactionDirection direction,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
