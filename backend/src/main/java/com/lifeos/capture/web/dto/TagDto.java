package com.lifeos.capture.web.dto;

import java.util.UUID;

public record TagDto(
        UUID id,
        String name,
        String normalizedName,
        String color
) {
}
