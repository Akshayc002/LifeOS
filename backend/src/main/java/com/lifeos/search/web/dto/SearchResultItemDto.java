package com.lifeos.search.web.dto;

import com.lifeos.search.SearchEntityType;
import java.time.Instant;
import java.util.UUID;

public record SearchResultItemDto(
        UUID id,
        SearchEntityType entityType,
        String title,
        String snippet,
        String status,
        String route,
        double score,
        Instant updatedAt
) {
}
