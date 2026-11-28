package com.lifeos.knowledge.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "knowledge_links")
public class KnowledgeLinkEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "source_item_id", nullable = false)
    private UUID sourceItemId;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 32)
    private KnowledgeLinkTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private UUID targetId;

    @Column(name = "relation_label", length = 80)
    private String relationLabel;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected KnowledgeLinkEntity() {
    }

    public KnowledgeLinkEntity(
            UUID id,
            UUID ownerUserId,
            UUID sourceItemId,
            KnowledgeLinkTargetType targetType,
            UUID targetId,
            String relationLabel,
            Instant createdAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.sourceItemId = sourceItemId;
        this.targetType = targetType;
        this.targetId = targetId;
        this.relationLabel = relationLabel;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public UUID getSourceItemId() {
        return sourceItemId;
    }

    public KnowledgeLinkTargetType getTargetType() {
        return targetType;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public String getRelationLabel() {
        return relationLabel;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
