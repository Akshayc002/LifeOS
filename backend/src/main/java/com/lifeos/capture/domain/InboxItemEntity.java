package com.lifeos.capture.domain;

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
@Table(name = "inbox_items")
public class InboxItemEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "title", length = 200)
    private String title;

    @Column(name = "raw_content", nullable = false, columnDefinition = "text")
    private String rawContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "capture_type", nullable = false, length = 32)
    private CaptureType captureType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private InboxStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 32)
    private CaptureSourceType sourceType;

    @Column(name = "source_url", length = 2048)
    private String sourceUrl;

    @Column(name = "normalized_url", length = 2048)
    private String normalizedUrl;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_metadata", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> sourceMetadata;

    @Column(name = "converted_entity_type", length = 40)
    private String convertedEntityType;

    @Column(name = "converted_entity_id")
    private UUID convertedEntityId;

    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected InboxItemEntity() {
    }

    public InboxItemEntity(
            UUID id,
            UUID ownerUserId,
            String title,
            String rawContent,
            CaptureType captureType,
            InboxStatus status,
            CaptureSourceType sourceType,
            String sourceUrl,
            String normalizedUrl,
            Map<String, Object> sourceMetadata,
            Instant capturedAt,
            Instant updatedAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.title = title;
        this.rawContent = rawContent;
        this.captureType = captureType;
        this.status = status;
        this.sourceType = sourceType;
        this.sourceUrl = sourceUrl;
        this.normalizedUrl = normalizedUrl;
        this.sourceMetadata = sourceMetadata == null ? Map.of() : Map.copyOf(sourceMetadata);
        this.capturedAt = capturedAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getRawContent() {
        return rawContent;
    }

    public CaptureType getCaptureType() {
        return captureType;
    }

    public void setCaptureType(CaptureType captureType) {
        this.captureType = captureType;
    }

    public InboxStatus getStatus() {
        return status;
    }

    public void setStatus(InboxStatus status) {
        this.status = status;
    }

    public CaptureSourceType getSourceType() {
        return sourceType;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public String getNormalizedUrl() {
        return normalizedUrl;
    }

    public void setNormalizedUrl(String normalizedUrl) {
        this.normalizedUrl = normalizedUrl;
    }

    public Map<String, Object> getSourceMetadata() {
        return sourceMetadata;
    }

    public String getConvertedEntityType() {
        return convertedEntityType;
    }

    public void setConvertedEntityType(String convertedEntityType) {
        this.convertedEntityType = convertedEntityType;
    }

    public UUID getConvertedEntityId() {
        return convertedEntityId;
    }

    public void setConvertedEntityId(UUID convertedEntityId) {
        this.convertedEntityId = convertedEntityId;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
