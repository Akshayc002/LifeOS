package com.lifeos.knowledge.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCollectionRequest(
        @NotBlank(message = "Collection name is required.")
        @Size(max = 120)
        String name,
        @Size(max = 2000)
        String description,
        @Size(max = 24)
        String color
) {
}
