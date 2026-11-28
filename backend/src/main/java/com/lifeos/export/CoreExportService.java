package com.lifeos.export;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.audit.AuditService;
import com.lifeos.capture.CaptureService;
import com.lifeos.capture.TagService;
import com.lifeos.capture.web.dto.InboxItemDto;
import com.lifeos.capture.web.dto.TagDto;
import com.lifeos.export.web.dto.CoreExportDto;
import com.lifeos.identity.IdentityService;
import com.lifeos.identity.domain.UserEntity;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.web.dto.UserPreferencesDto;
import com.lifeos.identity.web.dto.UserSummaryDto;
import com.lifeos.knowledge.KnowledgeService;
import com.lifeos.knowledge.web.dto.KnowledgeItemDto;
import com.lifeos.personal.ReminderService;
import com.lifeos.personal.web.dto.ReminderDto;
import com.lifeos.projects.IdeaService;
import com.lifeos.projects.ProjectService;
import com.lifeos.projects.TaskService;
import com.lifeos.projects.web.dto.IdeaDto;
import com.lifeos.projects.web.dto.ProjectDetailDto;
import com.lifeos.projects.web.dto.ProjectNoteDto;
import com.lifeos.projects.web.dto.ProjectSummaryDto;
import com.lifeos.projects.web.dto.TaskDto;
import com.lifeos.shared.web.ApiException;
import com.lifeos.shared.web.PageDto;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Generates portable JSON, CSV, and ZIP exports of all user-owned Phase 1 records.
 */
@Service
public class CoreExportService {

    private static final String EXPORT_VERSION = "1.0";
    private static final String STORAGE_MODEL = "PostgreSQL structured records + S3/MinIO object storage";

    private final UserRepository userRepository;
    private final IdentityService identityService;
    private final TagService tagService;
    private final CaptureService captureService;
    private final IdeaService ideaService;
    private final ProjectService projectService;
    private final TaskService taskService;
    private final ReminderService reminderService;
    private final KnowledgeService knowledgeService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public CoreExportService(
            UserRepository userRepository,
            IdentityService identityService,
            TagService tagService,
            CaptureService captureService,
            IdeaService ideaService,
            ProjectService projectService,
            TaskService taskService,
            ReminderService reminderService,
            KnowledgeService knowledgeService,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.identityService = identityService;
        this.tagService = tagService;
        this.captureService = captureService;
        this.ideaService = ideaService;
        this.projectService = projectService;
        this.taskService = taskService;
        this.reminderService = reminderService;
        this.knowledgeService = knowledgeService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public byte[] exportCoreJson(UUID ownerId) {
        CoreExportDto payload = buildCoreExport(ownerId);
        byte[] bytes = writeJsonBytes(payload);
        recordExportAudit(ownerId, "JSON", payload);
        return bytes;
    }

    @Transactional
    public byte[] exportTasksCsv(UUID ownerId) {
        List<TaskDto> allTasks = taskService.list(ownerId, null, null);
        byte[] bytes = buildTasksCsvBytes(allTasks);
        auditService.record(
                ownerId,
                "USER",
                "DATA_EXPORTED",
                "EXPORT",
                ownerId.toString(),
                Map.of("format", "TASKS_CSV", "taskCount", allTasks.size())
        );
        return bytes;
    }

    @Transactional
    public byte[] exportCoreZip(UUID ownerId) {
        CoreExportDto payload = buildCoreExport(ownerId);
        List<TaskDto> allTasks = collectAllTasks(payload);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            addZipEntry(zip, "lifeos-core.json", writeJsonBytes(payload));
            addZipEntry(zip, "inbox_items.csv", buildInboxCsvBytes(payload.inboxItems()));
            addZipEntry(zip, "ideas.csv", buildIdeasCsvBytes(payload.ideas()));
            addZipEntry(zip, "projects.csv", buildProjectsCsvBytes(payload.projects()));
            addZipEntry(zip, "tasks.csv", buildTasksCsvBytes(allTasks));
            addZipEntry(zip, "project_notes.csv", buildProjectNotesCsvBytes(payload.projects()));
            addZipEntry(zip, "reminders.csv", buildRemindersCsvBytes(payload.reminders()));
            addZipEntry(zip, "knowledge_items.csv", buildKnowledgeCsvBytes(payload.knowledgeItems()));
            addZipEntry(zip, "README.txt", buildReadmeText(payload).getBytes(StandardCharsets.UTF_8));
            zip.finish();
            recordExportAudit(ownerId, "ZIP", payload);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to assemble export archive.");
        }
    }

    private CoreExportDto buildCoreExport(UUID ownerId) {
        UserEntity user = userRepository.findById(ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        UserSummaryDto owner = new UserSummaryDto(user.getId(), user.getEmail(), user.getDisplayName());
        UserPreferencesDto prefs = identityService.getPreferences(ownerId);
        List<TagDto> tags = tagService.listTags(ownerId);

        List<InboxItemDto> inboxItems = collectAllPages(page -> captureService.list(ownerId, null, null, null, page, 100));
        List<IdeaDto> ideas = collectAllPages(page -> ideaService.list(ownerId, null, page, 100));

        List<ProjectSummaryDto> projectSummaries = projectService.listProjects(ownerId, null);
        List<ProjectDetailDto> projects = projectSummaries.stream()
                .map(p -> projectService.getDetail(ownerId, p.id()))
                .toList();

        List<TaskDto> standaloneTasks = taskService.list(ownerId, null, null).stream()
                .filter(t -> t.projectId() == null)
                .toList();
        List<ReminderDto> reminders = reminderService.list(ownerId, null);
        List<KnowledgeItemDto> knowledgeItems = knowledgeService.listItems(ownerId, null, null, null, null);

        return new CoreExportDto(
                Instant.now(),
                EXPORT_VERSION,
                STORAGE_MODEL,
                owner,
                prefs,
                tags,
                inboxItems,
                ideas,
                projects,
                standaloneTasks,
                reminders,
                knowledgeItems
        );
    }

    private <T> List<T> collectAllPages(IntFunction<PageDto<T>> fetcher) {
        List<T> all = new ArrayList<>();
        int page = 0;
        while (true) {
            PageDto<T> result = fetcher.apply(page);
            all.addAll(result.content());
            if (page + 1 >= result.totalPages() || result.content().isEmpty()) {
                break;
            }
            page++;
        }
        return all;
    }

    private byte[] writeJsonBytes(CoreExportDto payload) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(payload);
        } catch (JsonProcessingException ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to serialize export JSON.");
        }
    }

    private void recordExportAudit(UUID ownerId, String format, CoreExportDto payload) {
        auditService.record(
                ownerId,
                "USER",
                "DATA_EXPORTED",
                "EXPORT",
                ownerId.toString(),
                Map.of(
                        "format", format,
                        "inboxCount", payload.inboxItems().size(),
                        "ideaCount", payload.ideas().size(),
                        "projectCount", payload.projects().size(),
                        "reminderCount", payload.reminders().size()
                )
        );
    }

    private static List<TaskDto> collectAllTasks(CoreExportDto payload) {
        List<TaskDto> tasks = new ArrayList<>();
        for (ProjectDetailDto project : payload.projects()) {
            tasks.addAll(project.tasks());
        }
        tasks.addAll(payload.standaloneTasks());
        return tasks;
    }

    private static byte[] buildInboxCsvBytes(List<InboxItemDto> items) {
        return buildCsv(
                List.of("id", "title", "rawContent", "captureType", "status", "sourceType", "sourceUrl", "tags", "capturedAt", "updatedAt"),
                items.stream().map(i -> List.of(
                        str(i.id()),
                        str(i.title()),
                        str(i.rawContent()),
                        str(i.captureType()),
                        str(i.status()),
                        str(i.sourceType()),
                        str(i.sourceUrl()),
                        joinTags(i.tags()),
                        str(i.capturedAt()),
                        str(i.updatedAt())
                )).toList()
        );
    }

    private static byte[] buildIdeasCsvBytes(List<IdeaDto> ideas) {
        return buildCsv(
                List.of("id", "title", "description", "problemStatement", "targetUser", "potentialValue", "effortEstimate", "status", "convertedProjectId", "tags", "createdAt", "updatedAt"),
                ideas.stream().map(i -> List.of(
                        str(i.id()),
                        str(i.title()),
                        str(i.description()),
                        str(i.problemStatement()),
                        str(i.targetUser()),
                        str(i.potentialValue()),
                        str(i.effortEstimate()),
                        str(i.status()),
                        str(i.convertedProjectId()),
                        joinTags(i.tags()),
                        str(i.createdAt()),
                        str(i.updatedAt())
                )).toList()
        );
    }

    private static byte[] buildProjectsCsvBytes(List<ProjectDetailDto> projects) {
        return buildCsv(
                List.of("id", "title", "objective", "scope", "status", "priority", "startDate", "targetDate", "healthLevel", "tags", "createdAt", "updatedAt"),
                projects.stream().map(d -> {
                    ProjectSummaryDto p = d.project();
                    return List.of(
                            str(p.id()),
                            str(p.title()),
                            str(p.objective()),
                            str(p.scope()),
                            str(p.status()),
                            str(p.priority()),
                            str(p.startDate()),
                            str(p.targetDate()),
                            p.health() != null ? str(p.health().level()) : "",
                            joinTags(p.tags()),
                            str(p.createdAt()),
                            str(p.updatedAt())
                    );
                }).toList()
        );
    }

    private static byte[] buildTasksCsvBytes(List<TaskDto> tasks) {
        return buildCsv(
                List.of("id", "projectId", "milestoneId", "title", "description", "status", "priority", "dueAt", "completedAt", "recurrenceRule", "tags", "createdAt", "updatedAt"),
                tasks.stream().map(t -> List.of(
                        str(t.id()),
                        str(t.projectId()),
                        str(t.milestoneId()),
                        str(t.title()),
                        str(t.description()),
                        str(t.status()),
                        str(t.priority()),
                        str(t.dueAt()),
                        str(t.completedAt()),
                        str(t.recurrenceRule()),
                        joinTags(t.tags()),
                        str(t.createdAt()),
                        str(t.updatedAt())
                )).toList()
        );
    }

    private static byte[] buildProjectNotesCsvBytes(List<ProjectDetailDto> projects) {
        List<ProjectNoteDto> notes = projects.stream()
                .flatMap(p -> p.notes().stream())
                .toList();
        return buildCsv(
                List.of("id", "projectId", "title", "contentMd", "createdAt", "updatedAt"),
                notes.stream().map(n -> List.of(
                        str(n.id()),
                        str(n.projectId()),
                        str(n.title()),
                        str(n.contentMd()),
                        str(n.createdAt()),
                        str(n.updatedAt())
                )).toList()
        );
    }

    private static byte[] buildRemindersCsvBytes(List<ReminderDto> reminders) {
        return buildCsv(
                List.of("id", "title", "notes", "remindAt", "recurrence", "status", "completedAt", "createdAt", "updatedAt"),
                reminders.stream().map(r -> List.of(
                        str(r.id()),
                        str(r.title()),
                        str(r.notes()),
                        str(r.remindAt()),
                        str(r.recurrence()),
                        str(r.status()),
                        str(r.completedAt()),
                        str(r.createdAt()),
                        str(r.updatedAt())
                )).toList()
        );
    }

    private static byte[] buildKnowledgeCsvBytes(List<KnowledgeItemDto> items) {
        return buildCsv(
                List.of("id", "collectionName", "itemType", "title", "description", "sourceUrl", "sourceDomain", "extractionStatus", "originalFilename", "tags", "createdAt", "updatedAt"),
                items.stream().map(k -> List.of(
                        str(k.id()),
                        str(k.collectionName()),
                        str(k.itemType()),
                        str(k.title()),
                        str(k.description()),
                        str(k.sourceUrl()),
                        str(k.sourceDomain()),
                        str(k.extractionStatus()),
                        str(k.originalFilename()),
                        joinTags(k.tags()),
                        str(k.createdAt()),
                        str(k.updatedAt())
                )).toList()
        );
    }

    private static String buildReadmeText(CoreExportDto payload) {
        return """
                LifeOS Core Data Export (v%s)
                Exported At: %s
                Owner: %s (%s)
                Storage Model: %s

                Contents:
                - lifeos-core.json : Complete structured export (preferences, tags, inbox, ideas, projects, milestones, tasks, notes, reminders)
                - inbox_items.csv  : Capture Inbox items
                - ideas.csv        : Ideas Backlog records
                - projects.csv     : Projects summary records
                - tasks.csv        : Project & standalone tasks
                - project_notes.csv: Project markdown notes
                - reminders.csv    : Personal reminders
                """.formatted(
                payload.version(),
                payload.exportedAt(),
                payload.owner().displayName(),
                payload.owner().email(),
                payload.storageModel()
        );
    }

    private static void addZipEntry(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }

    private static byte[] buildCsv(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        appendCsvRow(sb, headers);
        for (List<String> row : rows) {
            appendCsvRow(sb, row);
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void appendCsvRow(StringBuilder sb, List<String> columns) {
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escapeCsv(columns.get(i)));
        }
        sb.append("\r\n");
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }

    private static String joinTags(List<TagDto> tags) {
        if (tags == null || tags.isEmpty()) {
            return "";
        }
        return tags.stream().map(TagDto::name).collect(Collectors.joining("; "));
    }

    private static String str(Object value) {
        return value == null ? "" : value.toString();
    }
}
