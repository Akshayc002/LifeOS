package com.lifeos.projects;

import com.lifeos.audit.AuditService;
import com.lifeos.capture.CaptureService;
import com.lifeos.capture.TagService;
import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.projects.domain.MilestoneEntity;
import com.lifeos.projects.domain.MilestoneRepository;
import com.lifeos.projects.domain.ProjectEntity;
import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.TaskEntity;
import com.lifeos.projects.domain.TaskRepository;
import com.lifeos.projects.domain.TaskStatus;
import com.lifeos.projects.web.dto.CreateTaskRequest;
import com.lifeos.projects.web.dto.TaskDto;
import com.lifeos.projects.web.dto.UpdateTaskRequest;
import com.lifeos.shared.web.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages standalone and project-linked tasks and Inbox-to-Task conversion.
 */
@Service
public class TaskService {

    public static final String ENTITY_TYPE_TASK = "TASK";

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final MilestoneRepository milestoneRepository;
    private final CaptureService captureService;
    private final TagService tagService;
    private final AuditService auditService;

    public TaskService(
            TaskRepository taskRepository,
            ProjectRepository projectRepository,
            MilestoneRepository milestoneRepository,
            CaptureService captureService,
            TagService tagService,
            AuditService auditService) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.milestoneRepository = milestoneRepository;
        this.captureService = captureService;
        this.tagService = tagService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<TaskDto> list(UUID ownerId, UUID projectId, TaskStatus status) {
        List<TaskEntity> entities = taskRepository.searchTasks(ownerId, projectId, status);
        List<UUID> ids = entities.stream().map(TaskEntity::getId).toList();
        Map<UUID, List<TagDto>> tagsByTask = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_TASK, ids);
        return entities.stream()
                .map(t -> toDto(t, tagsByTask.getOrDefault(t.getId(), List.of())))
                .toList();
    }

    @Transactional
    public TaskDto create(UUID ownerId, CreateTaskRequest request) {
        ProjectEntity project = validateProjectAndMilestone(ownerId, request.projectId(), request.milestoneId());

        Instant now = Instant.now();
        UUID taskId = UUID.randomUUID();
        TaskStatus status = request.status() != null ? request.status() : TaskStatus.TODO;
        Instant completedAt = status == TaskStatus.DONE ? now : null;

        TaskEntity entity = new TaskEntity(
                taskId,
                ownerId,
                request.projectId(),
                request.milestoneId(),
                request.title().trim(),
                normalizeOptional(request.description()),
                status,
                request.priority() != null ? request.priority() : ProjectPriority.MEDIUM,
                request.dueAt(),
                completedAt,
                normalizeOptional(request.recurrenceRule()),
                null,
                now,
                now
        );
        taskRepository.save(entity);
        List<TagDto> tags = tagService.replaceTags(ownerId, ENTITY_TYPE_TASK, taskId, request.tags());

        if (project != null) {
            project.setLastActivityAt(now);
            project.setUpdatedAt(now);
            projectRepository.save(project);
        }

        return toDto(entity, tags);
    }

    @Transactional
    public TaskDto convertFromInbox(UUID ownerId, UUID inboxItemId) {
        InboxItemDto inbox = captureService.getForConversion(ownerId, inboxItemId);
        Instant now = Instant.now();
        UUID taskId = UUID.randomUUID();

        String title = (inbox.title() != null && !inbox.title().isBlank())
                ? inbox.title().trim()
                : deriveTitle(inbox.rawContent());
        String description = inbox.sourceUrl() != null && !inbox.rawContent().contains(inbox.sourceUrl())
                ? inbox.rawContent() + "\n\nSource: " + inbox.sourceUrl()
                : inbox.rawContent();

        TaskEntity task = new TaskEntity(
                taskId,
                ownerId,
                null,
                null,
                title,
                description,
                TaskStatus.TODO,
                ProjectPriority.MEDIUM,
                null,
                null,
                null,
                inbox.id(),
                now,
                now
        );
        taskRepository.save(task);

        List<String> tagNames = inbox.tags().stream().map(TagDto::name).toList();
        List<TagDto> copiedTags = tagService.replaceTags(ownerId, ENTITY_TYPE_TASK, taskId, tagNames);

        captureService.markConverted(ownerId, inboxItemId, ENTITY_TYPE_TASK, taskId);
        auditService.record(
                ownerId,
                "USER",
                "INBOX_CONVERTED_TO_TASK",
                ENTITY_TYPE_TASK,
                taskId.toString(),
                Map.of("sourceInboxItemId", inboxItemId.toString())
        );

        return toDto(task, copiedTags);
    }

    @Transactional
    public TaskDto update(UUID ownerId, UUID taskId, UpdateTaskRequest request) {
        TaskEntity entity = taskRepository.findByIdAndOwnerUserId(taskId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Task not found."));

        UUID targetProjectId = request.projectId() != null ? request.projectId() : entity.getProjectId();
        UUID targetMilestoneId = Boolean.TRUE.equals(request.clearMilestone())
                ? null
                : (request.milestoneId() != null ? request.milestoneId() : entity.getMilestoneId());

        ProjectEntity project = validateProjectAndMilestone(ownerId, targetProjectId, targetMilestoneId);

        entity.setProjectId(targetProjectId);
        entity.setMilestoneId(targetMilestoneId);

        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Task title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.description() != null) {
            entity.setDescription(normalizeOptional(request.description()));
        }
        if (request.priority() != null) {
            entity.setPriority(request.priority());
        }
        if (Boolean.TRUE.equals(request.clearDueAt())) {
            entity.setDueAt(null);
        } else if (request.dueAt() != null) {
            entity.setDueAt(request.dueAt());
        }
        if (request.recurrenceRule() != null) {
            entity.setRecurrenceRule(normalizeOptional(request.recurrenceRule()));
        }

        Instant now = Instant.now();
        if (request.status() != null && request.status() != entity.getStatus()) {
            entity.setStatus(request.status());
            if (request.status() == TaskStatus.DONE) {
                if (entity.getCompletedAt() == null) {
                    entity.setCompletedAt(now);
                }
            } else {
                entity.setCompletedAt(null);
            }
        }

        entity.setUpdatedAt(now);
        taskRepository.save(entity);

        List<TagDto> tags = request.tags() != null
                ? tagService.replaceTags(ownerId, ENTITY_TYPE_TASK, taskId, request.tags())
                : tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_TASK, List.of(taskId))
                        .getOrDefault(taskId, List.of());

        if (project != null) {
            project.setLastActivityAt(now);
            project.setUpdatedAt(now);
            projectRepository.save(project);
        }

        return toDto(entity, tags);
    }

    @Transactional
    public void delete(UUID ownerId, UUID taskId) {
        TaskEntity entity = taskRepository.findByIdAndOwnerUserId(taskId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Task not found."));

        UUID projectId = entity.getProjectId();
        tagService.deleteAssociations(ownerId, ENTITY_TYPE_TASK, taskId);
        taskRepository.delete(entity);

        Instant now = Instant.now();
        if (projectId != null) {
            projectRepository.findByIdAndOwnerUserId(projectId, ownerId).ifPresent(project -> {
                project.setLastActivityAt(now);
                project.setUpdatedAt(now);
                projectRepository.save(project);
            });
        }

        auditService.record(
                ownerId,
                "USER",
                "TASK_DELETED",
                ENTITY_TYPE_TASK,
                taskId.toString(),
                Map.of("title", entity.getTitle())
        );
    }

    private ProjectEntity validateProjectAndMilestone(UUID ownerId, UUID projectId, UUID milestoneId) {
        ProjectEntity project = null;
        if (projectId != null) {
            project = projectRepository.findByIdAndOwnerUserId(projectId, ownerId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Project not found."));
        }
        if (milestoneId != null) {
            MilestoneEntity milestone = milestoneRepository.findByIdAndOwnerUserId(milestoneId, ownerId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Milestone not found."));
            if (projectId == null || !milestone.getProjectId().equals(projectId)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Milestone does not belong to the specified project.");
            }
        }
        return project;
    }

    public static TaskDto toDto(TaskEntity entity, List<TagDto> tags) {
        return new TaskDto(
                entity.getId(),
                entity.getProjectId(),
                entity.getMilestoneId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getStatus(),
                entity.getPriority(),
                entity.getDueAt(),
                entity.getCompletedAt(),
                entity.getRecurrenceRule(),
                entity.getSourceInboxItemId(),
                tags,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static String deriveTitle(String rawContent) {
        String firstLine = rawContent.lines().map(String::trim).filter(s -> !s.isEmpty()).findFirst().orElse("Captured Task");
        return firstLine.length() <= 160 ? firstLine : firstLine.substring(0, 157) + "...";
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
