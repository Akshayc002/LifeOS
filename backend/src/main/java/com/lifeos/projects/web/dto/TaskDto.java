package com.lifeos.projects.web.dto;

import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.TaskStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskDto(
        UUID id,
        UUID projectId,
        UUID milestoneId,
        String title,
        String description,
        TaskStatus status,
        ProjectPriority priority,
        Instant dueAt,
        Instant completedAt,
        String recurrenceRule,
        UUID sourceInboxItemId,
        List<TagDto> tags,
        Instant createdAt,
        Instant updatedAt
) {
}
