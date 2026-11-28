package com.lifeos.projects.web.dto;

import java.util.List;

public record ProjectDetailDto(
        ProjectSummaryDto project,
        List<MilestoneDto> milestones,
        List<TaskDto> tasks,
        List<ProjectNoteDto> notes,
        List<ProjectActivityDto> activity
) {
}
