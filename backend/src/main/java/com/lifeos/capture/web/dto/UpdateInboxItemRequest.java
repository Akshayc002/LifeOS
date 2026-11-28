package com.lifeos.capture.web.dto;

import com.lifeos.capture.domain.CaptureType;
import com.lifeos.capture.domain.InboxStatus;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateInboxItemRequest(
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        CaptureType captureType,

        InboxStatus status,

        @Size(max = 2048, message = "URL must be at most 2048 characters")
        String sourceUrl,

        @Size(max = 20, message = "At most 20 tags are allowed per item")
        List<@Size(max = 64) String> tags
) {
}
