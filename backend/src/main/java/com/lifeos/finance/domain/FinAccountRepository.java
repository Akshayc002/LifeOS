package com.lifeos.finance.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinAccountRepository extends JpaRepository<FinAccountEntity, UUID> {
    Optional<FinAccountEntity> findByIdAndOwnerUserId(UUID id, UUID ownerUserId);
    List<FinAccountEntity> findByOwnerUserIdOrderByArchivedAscNameAsc(UUID ownerUserId);
}
