package com.lifeos.export.web.dto;

import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.identity.web.dto.UserPreferencesDto;
import com.lifeos.identity.web.dto.UserSummaryDto;
import com.lifeos.knowledge.web.dto.KnowledgeItemDto;
import com.lifeos.personal.web.dto.ReminderDto;
import com.lifeos.projects.web.dto.IdeaDto;
import com.lifeos.projects.web.dto.ProjectDetailDto;
import com.lifeos.projects.web.dto.TaskDto;
import java.time.Instant;
import java.util.List;

public record CoreExportDto(
        Instant exportedAt,
        String version,
        String storageModel,
        UserSummaryDto owner,
        UserPreferencesDto preferences,
        List<TagDto> tags,
        List<InboxItemDto> inboxItems,
        List<IdeaDto> ideas,
        List<ProjectDetailDto> projects,
        List<TaskDto> standaloneTasks,
        List<ReminderDto> reminders,
        List<KnowledgeItemDto> knowledgeItems
) {
}
