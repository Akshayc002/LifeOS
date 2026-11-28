package com.lifeos.integrations.domain;

import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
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
@Table(name = "integration_sync_items")
public class IntegrationSyncItemEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 32)
    private IntegrationProvider provider;

    @Column(name = "item_kind", nullable = false, length = 32)
    private String itemKind;

    @Column(name = "external_id", nullable = false, length = 200)
    private String externalId;

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "subtitle", length = 400)
    private String subtitle;

    @Column(name = "external_url", length = 2048)
    private String externalUrl;

    @Column(name = "occurred_at")
    private Instant occurredAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> metadataJson;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;

    protected IntegrationSyncItemEntity() {}

    public IntegrationSyncItemEntity(
            UUID id,
            UUID ownerUserId,
            IntegrationProvider provider,
            String itemKind,
            String externalId,
            String title,
            String subtitle,
            String externalUrl,
            Instant occurredAt,
            Map<String, Object> metadataJson,
            Instant syncedAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.provider = provider;
        this.itemKind = itemKind;
        this.externalId = externalId;
        this.title = title;
        this.subtitle = subtitle;
        this.externalUrl = externalUrl;
        this.occurredAt = occurredAt;
        this.metadataJson = metadataJson != null ? metadataJson : Map.of();
        this.syncedAt = syncedAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public IntegrationProvider getProvider() { return provider; }
    public String getItemKind() { return itemKind; }
    public String getExternalId() { return externalId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }
    public String getExternalUrl() { return externalUrl; }
    public void setExternalUrl(String externalUrl) { this.externalUrl = externalUrl; }
    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }
    public Map<String, Object> getMetadataJson() { return metadataJson; }
    public void setMetadataJson(Map<String, Object> metadataJson) { this.metadataJson = metadataJson; }
    public Instant getSyncedAt() { return syncedAt; }
    public void setSyncedAt(Instant syncedAt) { this.syncedAt = syncedAt; }
}
