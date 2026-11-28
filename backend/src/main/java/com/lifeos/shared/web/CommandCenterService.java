package com.lifeos.shared.web;

import com.lifeos.capture.CaptureService;
import com.lifeos.capture.web.dto.InboxSummaryDto;
import com.lifeos.finance.FinanceService;
import com.lifeos.identity.IdentityService;
import com.lifeos.knowledge.KnowledgeService;
import com.lifeos.personal.ReminderService;
import com.lifeos.personal.domain.ReminderStatus;
import com.lifeos.personal.web.dto.ReminderDto;
import com.lifeos.projects.IdeaService;
import com.lifeos.projects.ProjectService;
import com.lifeos.projects.TaskService;
import com.lifeos.projects.domain.IdeaStatus;
import com.lifeos.projects.domain.ProjectStatus;
import com.lifeos.projects.domain.TaskStatus;
import com.lifeos.projects.web.dto.IdeaDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.TaskDto;
import com.lifeos.shared.web.dto.CommandCenterDto;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Composes the daily Command Center snapshot across module public services.
 */
@Service
public class CommandCenterService {

    private final IdentityService identityService;
    private final CaptureService captureService;
    private final ProjectService projectService;
    private final TaskService taskService;
    private final IdeaService ideaService;
    private final ReminderService reminderService;
    private final KnowledgeService knowledgeService;
    private final FinanceService financeService;
    private final Clock clock;

    @Autowired
    public CommandCenterService(
            IdentityService identityService,
            CaptureService captureService,
            ProjectService projectService,
            TaskService taskService,
            IdeaService ideaService,
            ReminderService reminderService,
            KnowledgeService knowledgeService,
            FinanceService financeService) {
        this(
                identityService,
                captureService,
                projectService,
                taskService,
                ideaService,
                reminderService,
                knowledgeService,
                financeService,
                Clock.systemUTC()
        );
    }

    public CommandCenterService(
            IdentityService identityService,
            CaptureService captureService,
            ProjectService projectService,
            TaskService taskService,
            IdeaService ideaService,
            ReminderService reminderService,
            KnowledgeService knowledgeService,
            FinanceService financeService,
            Clock clock) {
        this.identityService = identityService;
        this.captureService = captureService;
        this.projectService = projectService;
        this.taskService = taskService;
        this.ideaService = ideaService;
        this.reminderService = reminderService;
        this.knowledgeService = knowledgeService;
        this.financeService = financeService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CommandCenterDto getOverview(UUID ownerId) {
        String timezone = identityService.getPreferences(ownerId).timezone();
        ZoneId zoneId = ZoneId.of(timezone);
        Instant now = clock.instant();
        Instant endOfToday = LocalDate.now(zoneId).atTime(LocalTime.MAX).atZone(zoneId).toInstant();
        Instant sevenDaysAhead = now.plus(7, ChronoUnit.DAYS);

        List<TaskDto> allTasks = taskService.list(ownerId, null, null);
        List<TaskDto> openTasks = allTasks.stream()
                .filter(t -> t.status() != TaskStatus.DONE)
                .toList();

        List<TaskDto> overdueTasks = openTasks.stream()
                .filter(t -> t.dueAt() != null && t.dueAt().isBefore(now))
                .toList();

        List<TaskDto> todayTasks = openTasks.stream()
                .filter(t -> t.dueAt() != null && !t.dueAt().isBefore(now) && !t.dueAt().isAfter(endOfToday))
                .toList();

        List<ReminderDto> pendingReminders = reminderService.list(ownerId, ReminderStatus.PENDING);
        List<ReminderDto> overdueReminders = pendingReminders.stream()
                .filter(r -> r.remindAt().isBefore(now))
                .toList();
        List<ReminderDto> upcomingReminders = pendingReminders.stream()
                .filter(r -> !r.remindAt().isBefore(now) && !r.remindAt().isAfter(sevenDaysAhead))
                .toList();

        List<ProjectSummaryDto> activeProjects = projectService.listProjects(ownerId, ProjectStatus.ACTIVE);

        List<IdeaDto> allIdeas = ideaService.list(ownerId, null, 0, 50).content();
        List<IdeaDto> awaitingReview = allIdeas.stream()
                .filter(i -> i.status() == IdeaStatus.CAPTURED || i.status() == IdeaStatus.REVIEWING)
                .toList();

        InboxSummaryDto inboxSummary = captureService.summary(ownerId);

        return new CommandCenterDto(
                timezone,
                openTasks.size(),
                awaitingReview.size(),
                overdueTasks,
                todayTasks,
                overdueReminders,
                upcomingReminders,
                activeProjects,
                awaitingReview.stream().limit(5).toList(),
                inboxSummary,
                knowledgeService.listRecent(ownerId),
                financeService.getMonthlyReport(ownerId, YearMonth.now(zoneId).toString())
        );
    }
}
