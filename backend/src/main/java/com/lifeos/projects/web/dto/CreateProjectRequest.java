package com.lifeos.projects.web.dto;

import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.ProjectStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record CreateProjectRequest(
        @NotBlank(message = "Project title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 10000)
        String objective,

        @Size(max = 10000)
        String scope,

        ProjectStatus status,

        ProjectPriority priority,

        LocalDate startDate,

        LocalDate targetDate,

        @Size(max = 20)
        List<@Size(max = 64) String> tags
) {
}
