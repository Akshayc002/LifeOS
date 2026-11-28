package com.lifeos.integrations.web.dto;

import com.lifeos.integrations.domain.IntegrationEnums.ConnectionStatus;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationActionType;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import com.lifeos.integrations.domain.IntegrationEnums.ProposalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class IntegrationDtos {
    private IntegrationDtos() {}

    public record ConnectionDto(
            IntegrationProvider provider,
            ConnectionStatus status,
            boolean configured,
            String accountLabel,
            List<String> grantedScopes,
            Instant tokenExpiresAt,
            Instant lastSyncedAt,
            String lastError
    ) {}

    public record GoogleAuthUrlDto(
            String authorizationUrl,
            List<String> requestedScopes
    ) {}

    public record ConnectGithubRequest(
            @NotBlank(message = "GitHub personal access token is required.")
            @Size(max = 500)
            String personalAccessToken
    ) {}

    public record ProposeActionRequest(
            @NotNull IntegrationProvider provider,
            @NotNull IntegrationActionType actionType,
            @NotBlank @Size(max = 300) String summary,
            @NotNull Map<String, Object> payload
    ) {}

    public record ActionProposalDto(
            UUID id,
            IntegrationProvider provider,
            IntegrationActionType actionType,
            ProposalStatus status,
            String summary,
            Map<String, Object> payload,
            String externalId,
            String externalUrl,
            String errorMessage,
            Instant createdAt,
            Instant resolvedAt
    ) {}

    public record SyncedItemDto(
            UUID id,
            IntegrationProvider provider,
            String itemKind,
            String externalId,
            String title,
            String subtitle,
            String externalUrl,
            Instant occurredAt,
            Map<String, Object> metadata,
            Instant syncedAt
    ) {}

    public record IntegrationOverviewDto(
            List<ConnectionDto> connections,
            List<SyncedItemDto> syncedItems,
            List<ActionProposalDto> proposals
    ) {}
}
