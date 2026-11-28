package com.lifeos.projects.web.dto;

import com.lifeos.projects.domain.MilestoneStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record MilestoneDto(
        UUID id,
        UUID projectId,
        String title,
        String description,
        LocalDate targetDate,
        MilestoneStatus status,
        int sortOrder,
        Instant createdAt,
        Instant updatedAt
) {
}
