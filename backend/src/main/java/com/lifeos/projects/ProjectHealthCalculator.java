package com.lifeos.projects;

import com.lifeos.projects.domain.ProjectEntity;
import com.lifeos.projects.domain.ProjectStatus;
import com.lifeos.projects.domain.TaskEntity;
import com.lifeos.projects.domain.TaskStatus;
import com.lifeos.projects.web.dto.ProjectHealthDto;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Computes transparent, deterministic project health from overdue tasks, blocked work,
 * target dates, and activity recency.
 */
@Component
public class ProjectHealthCalculator {

    static final long STALE_WARNING_DAYS = 14;
    static final long STALE_CRITICAL_DAYS = 30;

    private final Clock clock;

    public ProjectHealthCalculator() {
        this(Clock.systemUTC());
    }

    public ProjectHealthCalculator(Clock clock) {
        this.clock = clock;
    }

    public ProjectHealthDto calculate(ProjectEntity project, List<TaskEntity> tasks) {
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock);

        long overdueCount = 0;
        long blockedCount = 0;
        long openCount = 0;
        long doneCount = 0;

        for (TaskEntity task : tasks) {
            if (task.getStatus() == TaskStatus.DONE) {
                doneCount++;
                continue;
            }
            openCount++;
            if (task.getStatus() == TaskStatus.BLOCKED) {
                blockedCount++;
            }
            if (task.getDueAt() != null && task.getDueAt().isBefore(now)) {
                overdueCount++;
            }
        }

        long daysSinceActivity = Math.max(0, Duration.between(project.getLastActivityAt(), now).toDays());

        if (project.getStatus() == ProjectStatus.COMPLETED || project.getStatus() == ProjectStatus.ARCHIVED) {
            return new ProjectHealthDto(
                    "INACTIVE",
                    overdueCount,
                    blockedCount,
                    openCount,
                    doneCount,
                    daysSinceActivity,
                    "Project is " + project.getStatus().name().toLowerCase() + " (" + doneCount + " done, " + openCount + " open)."
            );
        }

        boolean pastTargetDate = project.getTargetDate() != null && project.getTargetDate().isBefore(today);

        List<String> reasons = new ArrayList<>();
        if (overdueCount > 0) {
            reasons.add(overdueCount + " overdue task" + (overdueCount == 1 ? "" : "s"));
        }
        if (blockedCount > 0) {
            reasons.add(blockedCount + " blocked task" + (blockedCount == 1 ? "" : "s"));
        }
        if (pastTargetDate) {
            reasons.add("past target date (" + project.getTargetDate() + ")");
        }
        if (daysSinceActivity >= STALE_WARNING_DAYS) {
            reasons.add("no activity for " + daysSinceActivity + " days");
        }

        String level;
        if (overdueCount >= 3 || daysSinceActivity >= STALE_CRITICAL_DAYS || pastTargetDate) {
            level = "NEEDS_ATTENTION";
        } else if (overdueCount > 0 || blockedCount > 0 || daysSinceActivity >= STALE_WARNING_DAYS) {
            level = "AT_RISK";
        } else {
            level = "HEALTHY";
        }

        String explanation = reasons.isEmpty()
                ? "On track: 0 overdue tasks, active within " + daysSinceActivity + " day" + (daysSinceActivity == 1 ? "" : "s") + "."
                : String.join("; ", reasons) + ".";

        return new ProjectHealthDto(
                level,
                overdueCount,
                blockedCount,
                openCount,
                doneCount,
                daysSinceActivity,
                explanation
        );
    }
}
