package com.lifeos.assistant.web.dto;

import com.lifeos.assistant.domain.AssistantEnums.AssistantActionType;
import com.lifeos.assistant.domain.AssistantEnums.AssistantProposalStatus;
import com.lifeos.assistant.domain.AssistantEnums.AssistantProvider;
import com.lifeos.assistant.domain.AssistantEnums.InputMode;
import com.lifeos.assistant.domain.AssistantEnums.MessageRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AssistantDtos {
    private AssistantDtos() {}

    public record SourceCitationDto(
            String entityType,
            String id,
            String title,
            String snippet,
            String route
    ) {}

    public record ProposalDto(
            UUID id,
            UUID threadId,
            UUID messageId,
            AssistantActionType actionType,
            AssistantProposalStatus status,
            String summary,
            Map<String, Object> payload,
            String createdEntityType,
            UUID createdEntityId,
            String createdRoute,
            String errorMessage,
            Instant createdAt,
            Instant resolvedAt
    ) {}

    public record MessageDto(
            UUID id,
            UUID threadId,
            MessageRole role,
            String content,
            InputMode inputMode,
            String modelMode,
            List<SourceCitationDto> sources,
            List<ProposalDto> proposals,
            Instant createdAt
    ) {}

    public record ThreadSummaryDto(
            UUID id,
            String title,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record ThreadDetailDto(
            ThreadSummaryDto thread,
            List<MessageDto> messages
    ) {}

    public record CreateThreadRequest(
            @Size(max = 200) String title
    ) {}

    public record SendMessageRequest(
            @NotBlank(message = "Message cannot be empty.")
            @Size(max = 4000)
            String content,
            InputMode inputMode
    ) {}

    public record AssistantSettingsDto(
            AssistantProvider provider,
            String modelName,
            String baseUrl,
            boolean hasApiKey,
            boolean autoRunLowRisk,
            boolean voiceRepliesEnabled
    ) {}

    public record UpdateAssistantSettingsRequest(
            AssistantProvider provider,
            @Size(max = 120) String modelName,
            @Size(max = 500) String baseUrl,
            @Size(max = 500) String apiKey,
            Boolean clearApiKey,
            Boolean autoRunLowRisk,
            Boolean voiceRepliesEnabled
    ) {}

    public record TestAssistantConnectionDto(
            boolean ok,
            AssistantProvider provider,
            String modelName,
            String message
    ) {}
}
