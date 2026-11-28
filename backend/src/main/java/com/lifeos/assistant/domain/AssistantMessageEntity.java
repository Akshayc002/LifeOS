package com.lifeos.assistant.domain;

import com.lifeos.assistant.domain.AssistantEnums.InputMode;
import com.lifeos.assistant.domain.AssistantEnums.MessageRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "assistant_messages")
public class AssistantMessageEntity {

    @Id
    private UUID id;

    @Column(name = "thread_id", nullable = false)
    private UUID threadId;

    @Column(name = "owner_user_id", nullable = false)
    private UUID ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private MessageRole role;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(name = "input_mode", nullable = false, length = 16)
    private InputMode inputMode;

    @Column(name = "model_mode", nullable = false, length = 32)
    private String modelMode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sources_json", nullable = false, columnDefinition = "jsonb")
    private List<Map<String, Object>> sourcesJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AssistantMessageEntity() {}

    public AssistantMessageEntity(
            UUID id,
            UUID threadId,
            UUID ownerUserId,
            MessageRole role,
            String content,
            InputMode inputMode,
            String modelMode,
            List<Map<String, Object>> sourcesJson,
            Instant createdAt) {
        this.id = id;
        this.threadId = threadId;
        this.ownerUserId = ownerUserId;
        this.role = role;
        this.content = content;
        this.inputMode = inputMode;
        this.modelMode = modelMode;
        this.sourcesJson = sourcesJson != null ? sourcesJson : List.of();
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getThreadId() { return threadId; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public MessageRole getRole() { return role; }
    public String getContent() { return content; }
    public InputMode getInputMode() { return inputMode; }
    public String getModelMode() { return modelMode; }
    public List<Map<String, Object>> getSourcesJson() { return sourcesJson; }
    public Instant getCreatedAt() { return createdAt; }
}
