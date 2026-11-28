package com.lifeos.capture.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tags")
public class TagEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "name", nullable = false, length = 64)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 64)
    private String normalizedName;

    @Column(name = "color", length = 24)
    private String color;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TagEntity() {
    }

    public TagEntity(UUID id, UUID ownerUserId, String name, String normalizedName, String color, Instant createdAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.name = name;
        this.normalizedName = normalizedName;
        this.color = color;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public String getName() {
        return name;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public String getColor() {
        return color;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
