package com.lifeos.knowledge.web.dto;

import java.time.Instant;
import java.util.UUID;

public record KnowledgeCollectionDto(
        UUID id,
        String name,
        String description,
        String color,
        long itemCount,
        Instant createdAt,
        Instant updatedAt
) {
}
