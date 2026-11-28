package com.lifeos.projects;

import com.lifeos.audit.AuditService;
import com.lifeos.capture.CaptureService;
import com.lifeos.capture.TagService;
import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.projects.domain.IdeaEntity;
import com.lifeos.projects.domain.IdeaRepository;
import com.lifeos.projects.domain.IdeaStatus;
import com.lifeos.projects.domain.ProjectEntity;
import com.lifeos.projects.domain.ProjectPriority;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.ProjectStatus;
import com.lifeos.projects.web.dto.ConvertIdeaToProjectRequest;
import com.lifeos.projects.web.dto.CreateIdeaRequest;
import com.lifeos.projects.web.dto.IdeaDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.UpdateIdeaRequest;
import com.lifeos.shared.web.ApiException;
import com.lifeos.shared.web.PageDto;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the Idea backlog, triage workflow, and conversions from Inbox and into Projects.
 */
@Service
public class IdeaService {

    public static final String ENTITY_TYPE_IDEA = "IDEA";
    public static final String ENTITY_TYPE_PROJECT = "PROJECT";

    private final IdeaRepository ideaRepository;
    private final ProjectRepository projectRepository;
    private final ProjectService projectService;
    private final CaptureService captureService;
    private final TagService tagService;
    private final AuditService auditService;

    public IdeaService(
            IdeaRepository ideaRepository,
            ProjectRepository projectRepository,
            ProjectService projectService,
            CaptureService captureService,
            TagService tagService,
            AuditService auditService) {
        this.ideaRepository = ideaRepository;
        this.projectRepository = projectRepository;
        this.projectService = projectService;
        this.captureService = captureService;
        this.tagService = tagService;
        this.auditService = auditService;
    }

    @Transactional
    public IdeaDto create(UUID ownerId, CreateIdeaRequest request) {
        Instant now = Instant.now();
        UUID id = UUID.randomUUID();
        IdeaEntity entity = new IdeaEntity(
                id,
                ownerId,
                request.title().trim(),
                normalizeOptional(request.description()),
                normalizeOptional(request.problemStatement()),
                normalizeOptional(request.targetUser()),
                normalizeOptional(request.potentialValue()),
                request.effortEstimate(),
                request.status() != null ? request.status() : IdeaStatus.CAPTURED,
                null,
                now,
                now
        );
        ideaRepository.save(entity);
        List<TagDto> tags = tagService.replaceTags(ownerId, ENTITY_TYPE_IDEA, id, request.tags());
        return toDto(entity, tags);
    }

    @Transactional(readOnly = true)
    public PageDto<IdeaDto> list(UUID ownerId, IdeaStatus status, int page, int size) {
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Page<IdeaEntity> result = ideaRepository.findByOwnerAndOptionalStatus(
                ownerId,
                status,
                PageRequest.of(boundedPage, boundedSize)
        );
        List<UUID> ids = result.getContent().stream().map(IdeaEntity::getId).toList();
        Map<UUID, List<TagDto>> tagsByIdea = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_IDEA, ids);
        return PageDto.from(result.map(idea -> toDto(idea, tagsByIdea.getOrDefault(idea.getId(), List.of()))));
    }

    @Transactional
    public IdeaDto update(UUID ownerId, UUID ideaId, UpdateIdeaRequest request) {
        IdeaEntity entity = ideaRepository.findByIdAndOwnerUserId(ideaId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Idea not found."));

        if (request.title() != null) {
            String trimmed = request.title().trim();
            if (trimmed.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Idea title cannot be blank.");
            }
            entity.setTitle(trimmed);
        }
        if (request.description() != null) {
            entity.setDescription(normalizeOptional(request.description()));
        }
        if (request.problemStatement() != null) {
            entity.setProblemStatement(normalizeOptional(request.problemStatement()));
        }
        if (request.targetUser() != null) {
            entity.setTargetUser(normalizeOptional(request.targetUser()));
        }
        if (request.potentialValue() != null) {
            entity.setPotentialValue(normalizeOptional(request.potentialValue()));
        }
        if (request.effortEstimate() != null) {
            entity.setEffortEstimate(request.effortEstimate());
        }
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        entity.setUpdatedAt(Instant.now());
        ideaRepository.save(entity);

        List<TagDto> tags = request.tags() != null
                ? tagService.replaceTags(ownerId, ENTITY_TYPE_IDEA, ideaId, request.tags())
                : tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_IDEA, List.of(ideaId))
                        .getOrDefault(ideaId, List.of());

        return toDto(entity, tags);
    }

    @Transactional
    public IdeaDto convertFromInbox(UUID ownerId, UUID inboxItemId) {
        InboxItemDto inbox = captureService.getForConversion(ownerId, inboxItemId);
        Instant now = Instant.now();
        UUID ideaId = UUID.randomUUID();

        String derivedTitle = deriveTitle(inbox.title(), inbox.rawContent());
        String description = buildDescriptionFromInbox(inbox);

        IdeaEntity idea = new IdeaEntity(
                ideaId,
                ownerId,
                derivedTitle,
                description,
                null,
                null,
                null,
                null,
                IdeaStatus.CAPTURED,
                inbox.id(),
                now,
                now
        );
        ideaRepository.save(idea);

        List<String> tagNames = inbox.tags().stream().map(TagDto::name).toList();
        List<TagDto> copiedTags = tagService.replaceTags(ownerId, ENTITY_TYPE_IDEA, ideaId, tagNames);

        captureService.markConverted(ownerId, inboxItemId, ENTITY_TYPE_IDEA, ideaId);
        auditService.record(
                ownerId,
                "USER",
                "INBOX_CONVERTED_TO_IDEA",
                ENTITY_TYPE_IDEA,
                ideaId.toString(),
                Map.of("sourceInboxItemId", inboxItemId.toString())
        );

        return toDto(idea, copiedTags);
    }

    @Transactional
    public ProjectSummaryDto convertToProject(UUID ownerId, UUID ideaId, ConvertIdeaToProjectRequest request) {
        IdeaEntity idea = ideaRepository.findByIdAndOwnerUserId(ideaId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Idea not found."));

        if (idea.getConvertedProjectId() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "This idea was already converted into a project.");
        }
        if (idea.getStatus() != IdeaStatus.ACCEPTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Accept the idea before converting it into a project.");
        }

        Instant now = Instant.now();
        UUID projectId = UUID.randomUUID();
        String title = (request != null && request.title() != null && !request.title().isBlank())
                ? request.title().trim()
                : idea.getTitle();
        String objective = (request != null && request.objective() != null && !request.objective().isBlank())
                ? request.objective().trim()
                : firstNonBlank(idea.getProblemStatement(), idea.getDescription());
        String scope = (request != null && request.scope() != null && !request.scope().isBlank())
                ? request.scope().trim()
                : idea.getDescription();
        ProjectPriority priority = (request != null && request.priority() != null)
                ? request.priority()
                : ProjectPriority.MEDIUM;

        ProjectEntity project = new ProjectEntity(
                projectId,
                ownerId,
                title,
                objective,
                scope,
                ProjectStatus.PLANNED,
                priority,
                request != null ? request.startDate() : null,
                request != null ? request.targetDate() : null,
                idea.getId(),
                now,
                now,
                now
        );
        projectRepository.save(project);

        List<TagDto> ideaTags = tagService.loadTagsByEntity(ownerId, ENTITY_TYPE_IDEA, List.of(ideaId))
                .getOrDefault(ideaId, List.of());
        List<TagDto> projectTags = tagService.replaceTags(
                ownerId,
                ENTITY_TYPE_PROJECT,
                projectId,
                ideaTags.stream().map(TagDto::name).toList()
        );

        idea.setConvertedProjectId(projectId);
        idea.setUpdatedAt(now);
        ideaRepository.save(idea);

        auditService.record(
                ownerId,
                "USER",
                "IDEA_CONVERTED_TO_PROJECT",
                ENTITY_TYPE_PROJECT,
                projectId.toString(),
                Map.of("sourceIdeaId", ideaId.toString())
        );

        return projectService.toSummaryDto(project, projectTags, List.of());
    }

    @Transactional
    public void delete(UUID ownerId, UUID ideaId) {
        IdeaEntity entity = ideaRepository.findByIdAndOwnerUserId(ideaId, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Idea not found."));

        tagService.deleteAssociations(ownerId, ENTITY_TYPE_IDEA, ideaId);
        ideaRepository.delete(entity);

        auditService.record(
                ownerId,
                "USER",
                "IDEA_DELETED",
                ENTITY_TYPE_IDEA,
                ideaId.toString(),
                Map.of("status", entity.getStatus().name())
        );
    }

    private static String deriveTitle(String title, String rawContent) {
        if (title != null && !title.isBlank()) {
            return title.trim();
        }
        String firstLine = rawContent.lines().map(String::trim).filter(s -> !s.isEmpty()).findFirst().orElse("Captured Idea");
        return firstLine.length() <= 160 ? firstLine : firstLine.substring(0, 157) + "...";
    }

    private static String buildDescriptionFromInbox(InboxItemDto inbox) {
        if (inbox.sourceUrl() != null && !inbox.rawContent().contains(inbox.sourceUrl())) {
            return inbox.rawContent() + "\n\nSource: " + inbox.sourceUrl();
        }
        return inbox.rawContent();
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary;
        }
        return fallback;
    }

    private static IdeaDto toDto(IdeaEntity idea, List<TagDto> tags) {
        return new IdeaDto(
                idea.getId(),
                idea.getTitle(),
                idea.getDescription(),
                idea.getProblemStatement(),
                idea.getTargetUser(),
                idea.getPotentialValue(),
                idea.getEffortEstimate(),
                idea.getStatus(),
                idea.getSourceInboxItemId(),
                idea.getConvertedProjectId(),
                tags,
                idea.getCreatedAt(),
                idea.getUpdatedAt()
        );
    }
}
