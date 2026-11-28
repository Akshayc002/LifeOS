package com.lifeos.knowledge.web.dto;

import com.lifeos.knowledge.domain.KnowledgeLinkTargetType;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeLinkDto(
        UUID id,
        UUID sourceItemId,
        String sourceTitle,
        KnowledgeLinkTargetType targetType,
        UUID targetId,
        String targetTitle,
        String targetRoute,
        String relationLabel,
        Instant createdAt
) {
}
