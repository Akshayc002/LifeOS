package com.lifeos.integrations.domain;

import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationSyncItemRepository extends JpaRepository<IntegrationSyncItemEntity, UUID> {
    Optional<IntegrationSyncItemEntity> findByOwnerUserIdAndProviderAndItemKindAndExternalId(
            UUID ownerUserId, IntegrationProvider provider, String itemKind, String externalId);
    List<IntegrationSyncItemEntity> findByOwnerUserIdOrderByOccurredAtDescSyncedAtDesc(UUID ownerUserId);
    void deleteByOwnerUserIdAndProvider(UUID ownerUserId, IntegrationProvider provider);
}
