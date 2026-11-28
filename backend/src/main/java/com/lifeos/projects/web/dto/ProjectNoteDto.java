package com.lifeos.projects.web.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectNoteDto(
        UUID id,
        UUID projectId,
        String title,
        String contentMd,
        Instant createdAt,
        Instant updatedAt
) {
}
