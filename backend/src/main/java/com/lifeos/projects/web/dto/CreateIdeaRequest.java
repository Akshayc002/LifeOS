package com.lifeos.projects.web.dto;

import com.lifeos.projects.domain.EffortEstimate;
import com.lifeos.projects.domain.IdeaStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateIdeaRequest(
        @NotBlank(message = "Idea title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 20000)
        String description,

        @Size(max = 5000)
        String problemStatement,

        @Size(max = 200)
        String targetUser,

        @Size(max = 300)
        String potentialValue,

        EffortEstimate effortEstimate,

        IdeaStatus status,

        @Size(max = 20)
        List<@Size(max = 64) String> tags
) {
}
