package com.lifeos.capture.web.dto;

import com.lifeos.capture.domain.CaptureSourceType;
import com.lifeos.capture.domain.CaptureType;
import com.lifeos.capture.domain.InboxStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InboxItemDto(
        UUID id,
        String title,
        String rawContent,
        CaptureType captureType,
        InboxStatus status,
        CaptureSourceType sourceType,
        String sourceUrl,
        String normalizedUrl,
        String convertedEntityType,
        UUID convertedEntityId,
        List<TagDto> tags,
        List<DuplicateMatchDto> duplicateMatches,
        Instant capturedAt,
        Instant updatedAt
) {
}
