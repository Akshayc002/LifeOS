package com.lifeos.projects;

import static org.assertj.core.api.Assertions.assertThat;

import com.lifeos.projects.domain.ProjectEntity;
import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.ProjectStatus;
import com.lifeos.projects.domain.TaskEntity;
import com.lifeos.projects.domain.TaskStatus;
import com.lifeos.projects.web.dto.ProjectHealthDto;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectHealthCalculatorTest {

    private final Instant now = Instant.parse("2026-11-28T10:00:00Z");
    private final ProjectHealthCalculator calculator =
            new ProjectHealthCalculator(Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void healthyWhenNoOverdueOrBlockedAndRecentActivity() {
        ProjectEntity project = project(ProjectStatus.ACTIVE, now.minus(2, ChronoUnit.DAYS), null);
        TaskEntity done = task(TaskStatus.DONE, now.minus(5, ChronoUnit.DAYS));
        TaskEntity upcoming = task(TaskStatus.IN_PROGRESS, now.plus(3, ChronoUnit.DAYS));

        ProjectHealthDto health = calculator.calculate(project, List.of(done, upcoming));

        assertThat(health.level()).isEqualTo("HEALTHY");
        assertThat(health.overdueCount()).isZero();
        assertThat(health.doneTaskCount()).isEqualTo(1);
        assertThat(health.openTaskCount()).isEqualTo(1);
        assertThat(health.explanation()).contains("On track");
    }

    @Test
    void atRiskWhenOverdueOrStaleBetween14And30Days() {
        ProjectEntity project = project(ProjectStatus.ACTIVE, now.minus(16, ChronoUnit.DAYS), null);
        TaskEntity overdue = task(TaskStatus.TODO, now.minus(1, ChronoUnit.DAYS));

        ProjectHealthDto health = calculator.calculate(project, List.of(overdue));

        assertThat(health.level()).isEqualTo("AT_RISK");
        assertThat(health.overdueCount()).isEqualTo(1);
        assertThat(health.explanation()).contains("1 overdue task").contains("no activity for 16 days");
    }

    @Test
    void needsAttentionWhenThreeOrMoreOverdueOrPastTargetDate() {
        ProjectEntity project = project(ProjectStatus.ACTIVE, now, LocalDate.of(2026, 11, 20));
        TaskEntity t1 = task(TaskStatus.TODO, now.minus(1, ChronoUnit.DAYS));
        TaskEntity t2 = task(TaskStatus.IN_PROGRESS, now.minus(2, ChronoUnit.DAYS));
        TaskEntity t3 = task(TaskStatus.BLOCKED, now.minus(3, ChronoUnit.DAYS));

        ProjectHealthDto health = calculator.calculate(project, List.of(t1, t2, t3));

        assertThat(health.level()).isEqualTo("NEEDS_ATTENTION");
        assertThat(health.overdueCount()).isEqualTo(3);
        assertThat(health.blockedCount()).isEqualTo(1);
        assertThat(health.explanation()).contains("3 overdue tasks").contains("past target date");
    }

    private ProjectEntity project(ProjectStatus status, Instant lastActivityAt, LocalDate targetDate) {
        return new ProjectEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "Test Project",
                null,
                null,
                status,
                ProjectPriority.MEDIUM,
                null,
                targetDate,
                null,
                lastActivityAt,
                lastActivityAt,
                lastActivityAt
        );
    }

    private TaskEntity task(TaskStatus status, Instant dueAt) {
        return new TaskEntity(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "Task",
                null,
                status,
                ProjectPriority.MEDIUM,
                dueAt,
                status == TaskStatus.DONE ? now : null,
                null,
                null,
                now,
                now
        );
    }
}
