package com.lifeos.projects.web.dto;

import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.ProjectStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ProjectSummaryDto(
        UUID id,
        String title,
        String objective,
        String scope,
        ProjectStatus status,
        ProjectPriority priority,
        LocalDate startDate,
        LocalDate targetDate,
        UUID sourceIdeaId,
        List<TagDto> tags,
        ProjectHealthDto health,
        Instant lastActivityAt,
        Instant createdAt,
        Instant updatedAt
) {
}
