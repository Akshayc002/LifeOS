package com.lifeos.projects.web.dto;

import java.time.Instant;

public record ProjectActivityDto(
        String id,
        String kind,
        String summary,
        Instant occurredAt
) {
}
