package com.lifeos.shared.web.dto;

import com.lifeos.capture.web.dto.InboxSummaryDto;
import com.lifeos.finance.web.dto.PlanningDtos.MonthlyReportDto;
import com.lifeos.knowledge.web.dto.KnowledgeItemDto;
import com.lifeos.personal.web.dto.ReminderDto;
import com.lifeos.projects.web.dto.IdeaDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.TaskDto;
import java.util.List;

/**
 * Aggregated Command Center overview across Capture, Projects/Tasks, Ideas, Reminders, Knowledge Hub, and Finance.
 */
public record CommandCenterDto(
        String timezone,
        long openTasksCount,
        long ideasAwaitingReviewCount,
        List<TaskDto> overdueTasks,
        List<TaskDto> todayTasks,
        List<ReminderDto> overdueReminders,
        List<ReminderDto> upcomingReminders,
        List<ProjectSummaryDto> activeProjects,
        List<IdeaDto> recentIdeas,
        InboxSummaryDto inboxSummary,
        List<KnowledgeItemDto> recentKnowledge,
        MonthlyReportDto financeSummary
) {
}
