package com.lifeos.finance.web.dto;

import com.lifeos.finance.domain.CategoryKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CategoryDtos {
    private CategoryDtos() {}

    public record CategoryDto(
            UUID id,
            String name,
            CategoryKind kind,
            String color,
            Instant createdAt
    ) {}

    public record CreateCategoryRequest(
            @NotBlank(message = "Category name is required.")
            @Size(max = 80)
            String name,
            @NotNull(message = "Category kind is required.")
            CategoryKind kind,
            @Size(max = 24)
            String color
    ) {}
}
