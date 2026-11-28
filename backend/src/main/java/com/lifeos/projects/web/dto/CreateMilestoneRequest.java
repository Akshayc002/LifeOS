package com.lifeos.projects.web.dto;

import com.lifeos.projects.domain.MilestoneStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateMilestoneRequest(
        @NotBlank(message = "Milestone title is required")
        @Size(max = 200)
        String title,

        @Size(max = 5000)
        String description,

        LocalDate targetDate,

        MilestoneStatus status,

        Integer sortOrder
) {
}
