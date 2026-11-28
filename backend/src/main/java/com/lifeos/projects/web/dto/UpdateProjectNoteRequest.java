package com.lifeos.projects.web.dto;

import jakarta.validation.constraints.Size;

public record UpdateProjectNoteRequest(
        @Size(max = 200)
        String title,

        @Size(max = 50000)
        String contentMd
) {
}
