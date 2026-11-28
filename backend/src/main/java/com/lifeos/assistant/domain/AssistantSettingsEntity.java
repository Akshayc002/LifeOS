package com.lifeos.assistant.domain;

import com.lifeos.assistant.domain.AssistantEnums.AssistantProvider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "assistant_settings")
public class AssistantSettingsEntity {

    @Id
    @Column(name = "owner_user_id")
    private UUID ownerUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 32)
    private AssistantProvider provider;

    @Column(name = "model_name", length = 120)
    private String modelName;

    @Column(name = "base_url", length = 500)
    private String baseUrl;

    @Column(name = "encrypted_api_key", columnDefinition = "TEXT")
    private String encryptedApiKey;

    @Column(name = "auto_run_low_risk", nullable = false)
    private boolean autoRunLowRisk;

    @Column(name = "voice_replies_enabled", nullable = false)
    private boolean voiceRepliesEnabled;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AssistantSettingsEntity() {}

    public AssistantSettingsEntity(
            UUID ownerUserId,
            AssistantProvider provider,
            String modelName,
            String baseUrl,
            String encryptedApiKey,
            boolean autoRunLowRisk,
            boolean voiceRepliesEnabled,
            Instant updatedAt) {
        this.ownerUserId = ownerUserId;
        this.provider = provider;
        this.modelName = modelName;
        this.baseUrl = baseUrl;
        this.encryptedApiKey = encryptedApiKey;
        this.autoRunLowRisk = autoRunLowRisk;
        this.voiceRepliesEnabled = voiceRepliesEnabled;
        this.updatedAt = updatedAt;
    }

    public UUID getOwnerUserId() { return ownerUserId; }
    public AssistantProvider getProvider() { return provider; }
    public void setProvider(AssistantProvider provider) { this.provider = provider; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getEncryptedApiKey() { return encryptedApiKey; }
    public void setEncryptedApiKey(String encryptedApiKey) { this.encryptedApiKey = encryptedApiKey; }
    public boolean isAutoRunLowRisk() { return autoRunLowRisk; }
    public void setAutoRunLowRisk(boolean autoRunLowRisk) { this.autoRunLowRisk = autoRunLowRisk; }
    public boolean isVoiceRepliesEnabled() { return voiceRepliesEnabled; }
    public void setVoiceRepliesEnabled(boolean voiceRepliesEnabled) { this.voiceRepliesEnabled = voiceRepliesEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
