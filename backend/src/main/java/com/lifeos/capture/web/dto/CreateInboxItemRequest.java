package com.lifeos.capture.web.dto;

import com.lifeos.capture.domain.CaptureSourceType;
import com.lifeos.capture.domain.CaptureType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateInboxItemRequest(
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @NotBlank(message = "Content is required")
        @Size(max = 20000, message = "Content must be at most 20000 characters")
        String rawContent,

        CaptureType captureType,

        CaptureSourceType sourceType,

        @Size(max = 2048, message = "URL must be at most 2048 characters")
        String sourceUrl,

        @Size(max = 20, message = "At most 20 tags are allowed per item")
        List<@Size(max = 64) String> tags
) {
}
