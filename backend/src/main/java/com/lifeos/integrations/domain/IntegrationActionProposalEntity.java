package com.lifeos.integrations.domain;

import com.lifeos.integrations.domain.IntegrationEnums.IntegrationActionType;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import com.lifeos.integrations.domain.IntegrationEnums.ProposalStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "integration_action_proposals")
public class IntegrationActionProposalEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 32)
    private IntegrationProvider provider;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 40)
    private IntegrationActionType actionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private ProposalStatus status;

    @Column(name = "summary", nullable = false, length = 300)
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> payloadJson;

    @Column(name = "external_id", length = 200)
    private String externalId;

    @Column(name = "external_url", length = 2048)
    private String externalUrl;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected IntegrationActionProposalEntity() {}

    public IntegrationActionProposalEntity(
            UUID id,
            UUID ownerUserId,
            IntegrationProvider provider,
            IntegrationActionType actionType,
            ProposalStatus status,
            String summary,
            Map<String, Object> payloadJson,
            Instant createdAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.provider = provider;
        this.actionType = actionType;
        this.status = status;
        this.summary = summary;
        this.payloadJson = payloadJson != null ? payloadJson : Map.of();
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public IntegrationProvider getProvider() { return provider; }
    public IntegrationActionType getActionType() { return actionType; }
    public ProposalStatus getStatus() { return status; }
    public void setStatus(ProposalStatus status) { this.status = status; }
    public String getSummary() { return summary; }
    public Map<String, Object> getPayloadJson() { return payloadJson; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getExternalUrl() { return externalUrl; }
    public void setExternalUrl(String externalUrl) { this.externalUrl = externalUrl; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}
