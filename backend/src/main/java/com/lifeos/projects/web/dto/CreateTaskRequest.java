package com.lifeos.projects.web.dto;

import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateTaskRequest(
        UUID projectId,

        UUID milestoneId,

        @NotBlank(message = "Task title is required")
        @Size(max = 200)
        String title,

        @Size(max = 10000)
        String description,

        TaskStatus status,

        ProjectPriority priority,

        Instant dueAt,

        @Size(max = 120)
        String recurrenceRule,

        @Size(max = 20)
        List<@Size(max = 64) String> tags
) {
}
