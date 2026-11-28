package com.lifeos.finance.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FinTransactionSplitRepository extends JpaRepository<FinTransactionSplitEntity, UUID> {

    List<FinTransactionSplitEntity> findByOwnerUserIdAndTransactionIdIn(UUID ownerUserId, Collection<UUID> transactionIds);

    List<FinTransactionSplitEntity> findByOwnerUserIdAndTransactionId(UUID ownerUserId, UUID transactionId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM FinTransactionSplitEntity s WHERE s.ownerUserId = :ownerId AND s.transactionId = :txnId")
    void deleteByOwnerAndTransaction(@Param("ownerId") UUID ownerId, @Param("txnId") UUID txnId);
}
