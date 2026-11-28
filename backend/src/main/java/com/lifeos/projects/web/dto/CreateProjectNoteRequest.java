package com.lifeos.projects.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProjectNoteRequest(
        @NotBlank(message = "Note title is required")
        @Size(max = 200)
        String title,

        @NotBlank(message = "Note content is required")
        @Size(max = 50000)
        String contentMd
) {
}
