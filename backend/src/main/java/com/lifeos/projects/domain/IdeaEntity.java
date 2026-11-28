package com.lifeos.projects.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ideas")
public class IdeaEntity {

    @Id
    private UUID id;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "problem_statement", columnDefinition = "text")
    private String problemStatement;

    @Column(name = "target_user", length = 200)
    private String targetUser;

    @Column(name = "potential_value", length = 300)
    private String potentialValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "effort_estimate", length = 24)
    private EffortEstimate effortEstimate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private IdeaStatus status;

    @Column(name = "source_inbox_item_id")
    private UUID sourceInboxItemId;

    @Column(name = "converted_project_id")
    private UUID convertedProjectId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected IdeaEntity() {
    }

    public IdeaEntity(
            UUID id,
            UUID ownerUserId,
            String title,
            String description,
            String problemStatement,
            String targetUser,
            String potentialValue,
            EffortEstimate effortEstimate,
            IdeaStatus status,
            UUID sourceInboxItemId,
            Instant createdAt,
            Instant updatedAt) {
        this.id = id;
        this.ownerUserId = ownerUserId;
        this.title = title;
        this.description = description;
        this.problemStatement = problemStatement;
        this.targetUser = targetUser;
        this.potentialValue = potentialValue;
        this.effortEstimate = effortEstimate;
        this.status = status;
        this.sourceInboxItemId = sourceInboxItemId;
        this.createdAt = createdAt;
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

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getProblemStatement() {
        return problemStatement;
    }

    public void setProblemStatement(String problemStatement) {
        this.problemStatement = problemStatement;
    }

    public String getTargetUser() {
        return targetUser;
    }

    public void setTargetUser(String targetUser) {
        this.targetUser = targetUser;
    }

    public String getPotentialValue() {
        return potentialValue;
    }

    public void setPotentialValue(String potentialValue) {
        this.potentialValue = potentialValue;
    }

    public EffortEstimate getEffortEstimate() {
        return effortEstimate;
    }

    public void setEffortEstimate(EffortEstimate effortEstimate) {
        this.effortEstimate = effortEstimate;
    }

    public IdeaStatus getStatus() {
        return status;
    }

    public void setStatus(IdeaStatus status) {
        this.status = status;
    }

    public UUID getSourceInboxItemId() {
        return sourceInboxItemId;
    }

    public UUID getConvertedProjectId() {
        return convertedProjectId;
    }

    public void setConvertedProjectId(UUID convertedProjectId) {
        this.convertedProjectId = convertedProjectId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
