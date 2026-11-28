package com.lifeos.projects.web.dto;

import com.lifeos.projects.domain.ProjectPriority;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ConvertIdeaToProjectRequest(
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 10000)
        String objective,

        @Size(max = 10000)
        String scope,

        ProjectPriority priority,

        LocalDate startDate,

        LocalDate targetDate
) {
}
