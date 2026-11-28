package com.lifeos.capture.web.dto;

import com.lifeos.capture.domain.InboxStatus;
import java.time.Instant;
import java.util.UUID;

public record DuplicateMatchDto(
        UUID id,
        String title,
        String rawContent,
        InboxStatus status,
        Instant capturedAt
) {
}
