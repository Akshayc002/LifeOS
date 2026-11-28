package com.lifeos.assistant.domain;

import com.lifeos.assistant.domain.AssistantEnums.AssistantActionType;
import com.lifeos.assistant.domain.AssistantEnums.AssistantProposalStatus;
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
@Table(name = "assistant_proposals")
public class AssistantProposalEntity {

    @Id
    private UUID id;

    @Column(name = "thread_id", nullable = false)
    private UUID threadId;

    @Column(name = "message_id", nullable = false)
    private UUID messageId;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 32)
    private AssistantActionType actionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private AssistantProposalStatus status;

    @Column(name = "summary", nullable = false, length = 300)
    private String summary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_json", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> payloadJson;

    @Column(name = "created_entity_type", length = 40)
    private String createdEntityType;

    @Column(name = "created_entity_id")
    private UUID createdEntityId;

    @Column(name = "created_route", length = 255)
    private String createdRoute;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected AssistantProposalEntity() {}

    public AssistantProposalEntity(
            UUID id,
            UUID threadId,
            UUID messageId,
            UUID ownerUserId,
            AssistantActionType actionType,
            AssistantProposalStatus status,
            String summary,
            Map<String, Object> payloadJson,
            Instant createdAt) {
        this.id = id;
        this.threadId = threadId;
        this.messageId = messageId;
        this.ownerUserId = ownerUserId;
        this.actionType = actionType;
        this.status = status;
        this.summary = summary;
        this.payloadJson = payloadJson != null ? payloadJson : Map.of();
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getThreadId() { return threadId; }
    public UUID getMessageId() { return messageId; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public AssistantActionType getActionType() { return actionType; }
    public AssistantProposalStatus getStatus() { return status; }
    public void setStatus(AssistantProposalStatus status) { this.status = status; }
    public String getSummary() { return summary; }
    public Map<String, Object> getPayloadJson() { return payloadJson; }
    public String getCreatedEntityType() { return createdEntityType; }
    public void setCreatedEntityType(String createdEntityType) { this.createdEntityType = createdEntityType; }
    public UUID getCreatedEntityId() { return createdEntityId; }
    public void setCreatedEntityId(UUID createdEntityId) { this.createdEntityId = createdEntityId; }
    public String getCreatedRoute() { return createdRoute; }
    public void setCreatedRoute(String createdRoute) { this.createdRoute = createdRoute; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
}
