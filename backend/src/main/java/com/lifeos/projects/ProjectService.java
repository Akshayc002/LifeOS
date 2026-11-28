package com.lifeos.projects;

import com.lifeos.audit.AuditService;
import com.lifeos.capture.TagService;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.projects.domain.MilestoneEntity;
import com.lifeos.projects.domain.MilestoneRepository;
import com.lifeos.projects.domain.MilestoneStatus;
import com.lifeos.projects.domain.ProjectEntity;
import com.lifeos.projects.domain.ProjectNoteEntity;
import com.lifeos.projects.domain.ProjectNoteRepository;
import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.ProjectStatus;
import com.lifeos.projects.domain.TaskEntity;
import com.lifeos.projects.domain.TaskRepository;
import com.lifeos.projects.domain.TaskStatus;
import com.lifeos.projects.web.dto.CreateMilestoneRequest;
import com.lifeos.projects.web.dto.CreateProjectNoteRequest;
import com.lifeos.projects.web.dto.CreateProjectRequest;
import com.lifeos.projects.web.dto.MilestoneDto;
import com.lifeos.projects.web.dto.ProjectActivityDto;
import com.lifeos.projects.web.dto.ProjectDetailDto;
import com.lifeos.projects.web.dto.ProjectNoteDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.TaskDto;
import com.lifeos.projects.web.dto.UpdateMilestoneRequest;
import com.lifeos.projects.web.dto.UpdateProjectNoteRequest;
import com.lifeos.projects.web.dto.UpdateProjectRequest;
import com.lifeos.shared.web.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages Projects, Milestones, Project Notes, Health calculation, and Activity timelines.
 */
@Service
public class ProjectService {

    public static final String ENTITY_TYPE_PROJECT = "PROJECT";
    public static final String ENTITY_TYPE_TASK = "TASK";

    private final ProjectRepository projectRepository;
    private final MilestoneRepository milestoneRepository;
    private final TaskRepository taskRepository;
    private final ProjectNoteRepository noteRepository;
    private final ProjectHealthCalculator healthCalculator;
    private final TagService tagService;
    private final AuditService auditService;

    public ProjectService(
            ProjectRepository projectRepository,
            MilestoneRepository milestoneRepository,
            TaskRepository taskRepository,
            ProjectNoteRepository noteRepository,
            ProjectHealthCalculator healthCalculator,
            TagService tagService,
            AuditService auditService) {
        this.projectRepository = projectRepository;
        this.milestoneRepository = milestoneRepository;
        this.taskRepository = taskRepository;
        this.noteRepository = noteRepository;
        this.healthCalculator = healthCalculator;
        this.tagService = tagService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ProjectSummaryDto> listProjects(UUID ownerId, ProjectStatus statusFilter) {
        List<ProjectEntity> projects = projectRepository.findByOwnerUserIdOrderByUpdatedAtDesc(ownerId).stream()
                .filter(p -> statusFilter == null || p.getStatus() == statusFilter)
                .toList();

        List<UUID> projectIds = projects.stream().map(ProjectEntity::getId).toList();
        Map<UUID, List<TagDto>> tagsByProject = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_PROJECT, projectIds);
        Map<UUID, List<TaskEntity>> tasksByProject = taskRepository.searchTasks(ownerId, null, null).stream()
                .filter(t -> t.getProjectId() != null)
                .collect(Collectors.groupingBy(TaskEntity::getProjectId));

        return projects.stream()
                .map(p -> toSummaryDto(
                        p,
                        tagsByProject.getOrDefault(p.getId(), List.of()),
                        tasksByProject.getOrDefault(p.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public ProjectSummaryDto createProject(UUID ownerId, CreateProjectRequest request) {
        Instant now = Instant.now();
        UUID projectId = UUID.randomUUID();

        ProjectEntity entity = new ProjectEntity(
                projectId,
                ownerId,
                request.title().trim(),
                normalizeOptional(request.objective()),
                normalizeOptional(request.scope()),
                request.status() != null ? request.status() : ProjectStatus.PLANNED,
                request.priority() != null ? request.priority() : ProjectPriority.MEDIUM,
                request.startDate(),
                request.targetDate(),
                null,
                now,
                now,
                now
        );
        projectRepository.save(entity);
        List<TagDto> tags = tagService.replaceTags(ownerId, ENTITY_TYPE_PROJECT, projectId, request.tags());
        return toSummaryDto(entity, tags, List.of());
    }

    @Transactional(readOnly = true)
    public ProjectDetailDto getDetail(UUID ownerId, UUID projectId) {
        ProjectEntity project = requireOwnedProject(ownerId, projectId);
        List<TagDto> projectTags = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_PROJECT, List.of(projectId))
                .getOrDefault(projectId, List.of());
        List<MilestoneEntity> milestoneEntities =
                milestoneRepository.findByOwnerUserIdAndProjectIdOrderBySortOrderAscCreatedAtAsc(ownerId, projectId);
        List<TaskEntity> taskEntities =
                taskRepository.findByOwnerUserIdAndProjectIdOrderByCreatedAtDesc(ownerId, projectId);
        List<ProjectNoteEntity> noteEntities =
                noteRepository.findByOwnerUserIdAndProjectIdOrderByUpdatedAtDesc(ownerId, projectId);

        List<UUID> taskIds = taskEntities.stream().map(TaskEntity::getId).toList();
        Map<UUID, List<TagDto>> taskTags = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_TASK, taskIds);

        ProjectSummaryDto summary = toSummaryDto(project, projectTags, taskEntities);
        List<MilestoneDto> milestones = milestoneEntities.stream().map(ProjectService::toMilestoneDto).toList();
        List<TaskDto> tasks = taskEntities.stream()
                .map(t -> TaskService.toDto(t, taskTags.getOrDefault(t.getId(), List.of())))
                .toList();
        List<ProjectNoteDto> notes = noteEntities.stream().map(ProjectService::toNoteDto).toList();
        List<ProjectActivityDto> activity = buildActivityTimeline(project, milestoneEntities, taskEntities, noteEntities);

        return new ProjectDetailDto(summary, milestones, tasks, notes, activity);
    }

    @Transactional
    public ProjectSummaryDto updateProject(UUID ownerId, UUID projectId, UpdateProjectRequest request) {
        ProjectEntity entity = requireOwnedProject(ownerId, projectId);

        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Project title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.objective() != null) {
            entity.setObjective(normalizeOptional(request.objective()));
        }
        if (request.scope() != null) {
            entity.setScope(normalizeOptional(request.scope()));
        }
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        if (request.priority() != null) {
            entity.setPriority(request.priority());
        }
        if (request.startDate() != null) {
            entity.setStartDate(request.startDate());
        }
        if (request.targetDate() != null) {
            entity.setTargetDate(request.targetDate());
        }

        Instant now = Instant.now();
        entity.setLastActivityAt(now);
        entity.setUpdatedAt(now);
        projectRepository.save(entity);

        List<TagDto> tags = request.tags() != null
                ? tagService.replaceTags(ownerId, ENTITY_TYPE_PROJECT, projectId, request.tags())
                : tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_PROJECT, List.of(projectId))
                        .getOrDefault(projectId, List.of());

        List<TaskEntity> tasks = taskRepository.findByOwnerUserIdAndProjectIdOrderByCreatedAtDesc(ownerId, projectId);
        return toSummaryDto(entity, tags, tasks);
    }

    @Transactional
    public void deleteProject(UUID ownerId, UUID projectId) {
        ProjectEntity entity = requireOwnedProject(ownerId, projectId);

        List<TaskEntity> tasks = taskRepository.findByOwnerUserIdAndProjectIdOrderByCreatedAtDesc(ownerId, projectId);
        for (TaskEntity task : tasks) {
            tagService.deleteAssociations(ownerId, ENTITY_TYPE_TASK, task.getId());
        }
        tagService.deleteAssociations(ownerId, ENTITY_TYPE_PROJECT, projectId);
        projectRepository.delete(entity);

        auditService.record(
                ownerId,
                "USER",
                "PROJECT_DELETED",
                ENTITY_TYPE_PROJECT,
                projectId.toString(),
                Map.of("title", entity.getTitle())
        );
    }

    @Transactional
    public MilestoneDto createMilestone(UUID ownerId, UUID projectId, CreateMilestoneRequest request) {
        ProjectEntity project = requireOwnedProject(ownerId, projectId);
        Instant now = Instant.now();
        MilestoneEntity entity = new MilestoneEntity(
                UUID.randomUUID(),
                ownerId,
                projectId,
                request.title().trim(),
                normalizeOptional(request.description()),
                request.targetDate(),
                request.status() != null ? request.status() : MilestoneStatus.PLANNED,
                request.sortOrder() != null ? request.sortOrder() : 0,
                now,
                now
        );
        milestoneRepository.save(entity);
        touchProjectActivity(project, now);
        return toMilestoneDto(entity);
    }

    @Transactional
    public MilestoneDto updateMilestone(UUID ownerId, UUID milestoneId, UpdateMilestoneRequest request) {
        MilestoneEntity entity = milestoneRepository.findByIdAndOwnerUserId(milestoneId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Milestone not found."));
        ProjectEntity project = requireOwnedProject(ownerId, entity.getProjectId());

        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Milestone title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.description() != null) {
            entity.setDescription(normalizeOptional(request.description()));
        }
        if (request.targetDate() != null) {
            entity.setTargetDate(request.targetDate());
        }
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        if (request.sortOrder() != null) {
            entity.setSortOrder(request.sortOrder());
        }
        Instant now = Instant.now();
        entity.setUpdatedAt(now);
        milestoneRepository.save(entity);
        touchProjectActivity(project, now);
        return toMilestoneDto(entity);
    }

    @Transactional
    public void deleteMilestone(UUID ownerId, UUID milestoneId) {
        MilestoneEntity entity = milestoneRepository.findByIdAndOwnerUserId(milestoneId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Milestone not found."));
        ProjectEntity project = requireOwnedProject(ownerId, entity.getProjectId());
        milestoneRepository.delete(entity);
        touchProjectActivity(project, Instant.now());
    }

    @Transactional
    public ProjectNoteDto createNote(UUID ownerId, UUID projectId, CreateProjectNoteRequest request) {
        ProjectEntity project = requireOwnedProject(ownerId, projectId);
        Instant now = Instant.now();
        ProjectNoteEntity entity = new ProjectNoteEntity(
                UUID.randomUUID(),
                ownerId,
                projectId,
                request.title().trim(),
                request.contentMd().trim(),
                now,
                now
        );
        noteRepository.save(entity);
        touchProjectActivity(project, now);
        return toNoteDto(entity);
    }

    @Transactional
    public ProjectNoteDto updateNote(UUID ownerId, UUID noteId, UpdateProjectNoteRequest request) {
        ProjectNoteEntity entity = noteRepository.findByIdAndOwnerUserId(noteId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Project note not found."));
        ProjectEntity project = requireOwnedProject(ownerId, entity.getProjectId());

        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Note title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.contentMd() != null) {
            String trimmed = request.contentMd().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Note content cannot be blank.");
            }
            entity.setContentMd(trimmed);
        }
        Instant now = Instant.now();
        entity.setUpdatedAt(now);
        noteRepository.save(entity);
        touchProjectActivity(project, now);
        return toNoteDto(entity);
    }

    @Transactional
    public void deleteNote(UUID ownerId, UUID noteId) {
        ProjectNoteEntity entity = noteRepository.findByIdAndOwnerUserId(noteId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Project note not found."));
        ProjectEntity project = requireOwnedProject(ownerId, entity.getProjectId());
        noteRepository.delete(entity);
        touchProjectActivity(project, Instant.now());
    }

    public ProjectSummaryDto toSummaryDto(ProjectEntity project, List<TagDto> tags, List<TaskEntity> tasks) {
        return new ProjectSummaryDto(
                project.getId(),
                project.getTitle(),
                project.getObjective(),
                project.getScope(),
                project.getStatus(),
                project.getPriority(),
                project.getStartDate(),
                project.getTargetDate(),
                project.getSourceIdeaId(),
                tags,
                healthCalculator.calculate(project, tasks),
                project.getLastActivityAt(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }

    private ProjectEntity requireOwnedProject(UUID ownerId, UUID projectId) {
        return projectRepository.findByIdAndOwnerUserId(projectId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private void touchProjectActivity(ProjectEntity project, Instant now) {
        project.setLastActivityAt(now);
        project.setUpdatedAt(now);
        projectRepository.save(project);
    }

    private static List<ProjectActivityDto> buildActivityTimeline(
            ProjectEntity project,
            List<MilestoneEntity> milestones,
            List<TaskEntity> tasks,
            List<ProjectNoteEntity> notes) {
        List<ProjectActivityDto> events = new ArrayList<>();
        events.add(new ProjectActivityDto(
                "project-created-" + project.getId(),
                "PROJECT",
                "Project created (" + project.getTitle() + ")",
                project.getCreatedAt()
        ));

        for (MilestoneEntity m : milestones) {
            events.add(new ProjectActivityDto(
                    "milestone-" + m.getId(),
                    "MILESTONE",
                    "Milestone \"" + m.getTitle() + "\" (" + m.getStatus().name() + ")",
                    m.getUpdatedAt()
            ));
        }

        for (TaskEntity t : tasks) {
            String msg = t.getStatus() == TaskStatus.DONE
                    ? "Completed task \"" + t.getTitle() + "\""
                    : "Task \"" + t.getTitle() + "\" (" + t.getStatus().name() + ")";
            Instant timestamp = t.getCompletedAt() != null ? t.getCompletedAt() : t.getUpdatedAt();
            events.add(new ProjectActivityDto("task-" + t.getId(), "TASK", msg, timestamp));
        }

        for (ProjectNoteEntity n : notes) {
            events.add(new ProjectActivityDto(
                    "note-" + n.getId(),
                    "NOTE",
                    "Note \"" + n.getTitle() + "\"",
                    n.getUpdatedAt()
            ));
        }

        return events.stream()
                .sorted(Comparator.comparing(ProjectActivityDto::occurredAt).reversed())
                .limit(25)
                .toList();
    }

    private static MilestoneDto toMilestoneDto(MilestoneEntity entity) {
        return new MilestoneDto(
                entity.getId(),
                entity.getProjectId(),
                entity.getTitle(),
                entity.getDescription(),
                entity.getTargetDate(),
                entity.getStatus(),
                entity.getSortOrder(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static ProjectNoteDto toNoteDto(ProjectNoteEntity entity) {
        return new ProjectNoteDto(
                entity.getId(),
                entity.getProjectId(),
                entity.getTitle(),
                entity.getContentMd(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
