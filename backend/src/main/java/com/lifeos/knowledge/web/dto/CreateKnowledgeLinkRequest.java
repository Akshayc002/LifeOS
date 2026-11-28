package com.lifeos.knowledge.web.dto;

import com.lifeos.knowledge.domain.KnowledgeLinkTargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateKnowledgeLinkRequest(
        @NotNull(message = "Target type is required.")
        KnowledgeLinkTargetType targetType,
        @NotNull(message = "Target ID is required.")
        UUID targetId,
        @Size(max = 80)
        String relationLabel
) {
}
