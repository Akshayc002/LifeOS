package com.lifeos.integrations.domain;

import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntegrationConnectionRepository extends JpaRepository<IntegrationConnectionEntity, UUID> {
    Optional<IntegrationConnectionEntity> findByOwnerUserIdAndProvider(UUID ownerUserId, IntegrationProvider provider);
    Optional<IntegrationConnectionEntity> findByOauthStateAndProvider(String oauthState, IntegrationProvider provider);
    List<IntegrationConnectionEntity> findByOwnerUserIdOrderByProviderAsc(UUID ownerUserId);
}
