package com.lifeos.projects.web.dto;

import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.projects.domain.EffortEstimate;
import com.lifeos.projects.domain.IdeaStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IdeaDto(
        UUID id,
        String title,
        String description,
        String problemStatement,
        String targetUser,
        String potentialValue,
        EffortEstimate effortEstimate,
        IdeaStatus status,
        UUID sourceInboxItemId,
        UUID convertedProjectId,
        List<TagDto> tags,
        Instant createdAt,
        Instant updatedAt
) {
}
