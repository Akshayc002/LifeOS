package com.lifeos.projects;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.AbstractIntegrationTest;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.capture.domain.EntityTagRepository;
import com.lifeos.capture.domain.InboxItemRepository;
import com.lifeos.capture.domain.TagRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import com.lifeos.projects.domain.IdeaRepository;
import com.lifeos.projects.domain.MilestoneRepository;
import com.lifeos.projects.domain.ProjectNoteRepository;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.TaskRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class ProjectStudioIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectNoteRepository noteRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private MilestoneRepository milestoneRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private IdeaRepository ideaRepository;

    @Autowired
    private EntityTagRepository entityTagRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private InboxItemRepository inboxItemRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private UserPreferenceRepository preferenceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthRateLimiter rateLimiter;

    private Cookie xsrf;
    private MockHttpSession ownerSession;

    @BeforeEach
    void setupOwner() throws Exception {
        noteRepository.deleteAll();
        taskRepository.deleteAll();
        milestoneRepository.deleteAll();
        projectRepository.deleteAll();
        ideaRepository.deleteAll();
        entityTagRepository.deleteAll();
        tagRepository.deleteAll();
        inboxItemRepository.deleteAll();
        auditEventRepository.deleteAll();
        preferenceRepository.deleteAll();
        userRepository.deleteAll();
        rateLimiter.reset("login:127.0.0.1");
        rateLimiter.reset("bootstrap:127.0.0.1");

        MvcResult statusRes = mockMvc.perform(get("/api/v1/auth/status")).andReturn();
        xsrf = statusRes.getResponse().getCookie("XSRF-TOKEN");

        MvcResult bootstrap = mockMvc.perform(post("/api/v1/auth/bootstrap")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "akshay@example.com",
                                  "displayName": "Akshay",
                                  "password": "StrongPassword!123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        ownerSession = (MockHttpSession) bootstrap.getRequest().getSession(false);
    }

    @Test
    void fullProjectMilestonesTasksNotesHealthAndArchiveLifecycle() throws Exception {
        mockMvc.perform(get("/api/v1/projects")).andExpect(status().isUnauthorized());

        // 1. Create project
        MvcResult projRes = mockMvc.perform(post("/api/v1/projects")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "LifeOS v1",
                                  "objective": "Ship personal command center",
                                  "status": "ACTIVE",
                                  "priority": "HIGH",
                                  "tags": ["lifeos", "core"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.health.level").value("HEALTHY"))
                .andReturn();
        String projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Add milestone
        MvcResult milestoneRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/milestones")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Phase 1 Daily Loop",
                                  "status": "IN_PROGRESS",
                                  "targetDate": "2026-12-15"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andReturn();
        String milestoneId = objectMapper.readTree(milestoneRes.getResponse().getContentAsString()).get("id").asText();

        // 3. Add an overdue task -> health reflects AT_RISK with explanation
        String overdueIso = Instant.now().minus(2, ChronoUnit.DAYS).toString();
        MvcResult taskRes = mockMvc.perform(post("/api/v1/tasks")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "projectId": "%s",
                                  "milestoneId": "%s",
                                  "title": "Finish Kanban view",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "dueAt": "%s",
                                  "tags": ["ui"]
                                }
                                """.formatted(projectId, milestoneId, overdueIso)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andReturn();
        String taskId = objectMapper.readTree(taskRes.getResponse().getContentAsString()).get("id").asText();

        // 4. Add a project note
        MvcResult noteRes = mockMvc.perform(post("/api/v1/projects/" + projectId + "/notes")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Architecture Notes",
                                  "contentMd": "Use modular monolith boundaries."
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String noteId = objectMapper.readTree(noteRes.getResponse().getContentAsString()).get("id").asText();

        // 5. Inspect Project Detail (health = AT_RISK, milestones, tasks, notes, activity)
        mockMvc.perform(get("/api/v1/projects/" + projectId).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.health.level").value("AT_RISK"))
                .andExpect(jsonPath("$.project.health.overdueCount").value(1))
                .andExpect(jsonPath("$.milestones.length()").value(1))
                .andExpect(jsonPath("$.tasks.length()").value(1))
                .andExpect(jsonPath("$.notes.length()").value(1))
                .andExpect(jsonPath("$.activity.length()").value(4));

        // 6. Move task to DONE -> completedAt populated & health returns to HEALTHY
        mockMvc.perform(patch("/api/v1/tasks/" + taskId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());

        mockMvc.perform(get("/api/v1/projects/" + projectId).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.project.health.level").value("HEALTHY"))
                .andExpect(jsonPath("$.project.health.doneTaskCount").value(1));

        // 7. Convert Inbox item -> Task
        MvcResult inboxRes = mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rawContent\": \"Renew domain certificate\", \"tags\": [\"ops\"]}"))
                .andExpect(status().isCreated())
                .andReturn();
        String inboxId = objectMapper.readTree(inboxRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/tasks/from-inbox/" + inboxId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Renew domain certificate"))
                .andExpect(jsonPath("$.sourceInboxItemId").value(inboxId))
                .andExpect(jsonPath("$.tags.length()").value(1));

        // 8. Delete note, archive project, then delete project
        mockMvc.perform(delete("/api/v1/project-notes/" + noteId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch("/api/v1/projects/" + projectId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"ARCHIVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.health.level").value("INACTIVE"));

        mockMvc.perform(delete("/api/v1/projects/" + projectId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/projects/" + projectId).session(ownerSession))
                .andExpect(status().isNotFound());
    }
}
