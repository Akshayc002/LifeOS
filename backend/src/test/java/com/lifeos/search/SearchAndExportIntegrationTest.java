package com.lifeos.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.AbstractIntegrationTest;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.capture.domain.EntityTagRepository;
import com.lifeos.capture.domain.InboxItemRepository;
import com.lifeos.capture.domain.TagRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import com.lifeos.personal.domain.ReminderRepository;
import com.lifeos.projects.domain.IdeaRepository;
import com.lifeos.projects.domain.MilestoneRepository;
import com.lifeos.projects.domain.ProjectNoteRepository;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.TaskRepository;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class SearchAndExportIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ReminderRepository reminderRepository;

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
        reminderRepository.deleteAll();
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

        MvcResult init = mockMvc.perform(get("/api/v1/auth/status"))
                .andExpect(status().isOk())
                .andReturn();
        xsrf = init.getResponse().getCookie("XSRF-TOKEN");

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
    void fullTextSearchAndCoreExportsWorkAcrossModules() throws Exception {
        mockMvc.perform(get("/api/v1/search").param("q", "solar")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/export/core.json")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/export/tasks.csv")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/export/core.zip")).andExpect(status().isUnauthorized());

        // Seed data across all 6 searchable entity types with shared keyword "solar"
        mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Solar inverter datasheet",
                                  "rawContent": "Compare hybrid solar inverter efficiency specs",
                                  "tags": ["energy"]
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/ideas")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Rooftop Solar Monitoring",
                                  "description": "Track daily solar generation vs utility tariff"
                                }
                                """))
                .andExpect(status().isCreated());

        MvcResult projRes = mockMvc.perform(post("/api/v1/projects")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Home Solar Setup",
                                  "objective": "Install 5kW rooftop array",
                                  "status": "ACTIVE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/projects/" + projectId + "/notes")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Vendor quotes",
                                  "contentMd": "Received quotes for monocrystalline solar panels."
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tasks")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "projectId": "%s",
                                  "title": "Inspect rooftop solar wiring",
                                  "description": "Coordinate electrical grounding check, panel placement"
                                }
                                """.formatted(projectId)))
                .andExpect(status().isCreated());

        Instant remindAt = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        mockMvc.perform(post("/api/v1/reminders")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Call solar installer",
                                  "remindAt": "%s"
                                }
                                """.formatted(remindAt.toString())))
                .andExpect(status().isCreated());

        // Global search hits all 6 modules
        MvcResult searchRes = mockMvc.perform(get("/api/v1/search")
                        .session(ownerSession)
                        .param("q", "solar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(6))
                .andReturn();

        JsonNode resultsNode = objectMapper.readTree(searchRes.getResponse().getContentAsString()).get("results");
        Set<String> foundTypes = new HashSet<>();
        for (JsonNode item : resultsNode) {
            foundTypes.add(item.get("entityType").asText());
        }
        assertThat(foundTypes).containsExactlyInAnyOrder(
                "INBOX_ITEM", "IDEA", "PROJECT", "TASK", "PROJECT_NOTE", "REMINDER"
        );

        // Filtered search works
        mockMvc.perform(get("/api/v1/search")
                        .session(ownerSession)
                        .param("q", "solar")
                        .param("types", "PROJECT,TASK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2));

        // Core JSON export
        MvcResult jsonExport = mockMvc.perform(get("/api/v1/export/core.json").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".json")))
                .andReturn();

        JsonNode exportJson = objectMapper.readTree(jsonExport.getResponse().getContentAsByteArray());
        assertThat(exportJson.get("inboxItems")).hasSize(1);
        assertThat(exportJson.get("ideas")).hasSize(1);
        assertThat(exportJson.get("projects")).hasSize(1);
        assertThat(exportJson.get("projects").get(0).get("tasks")).hasSize(1);
        assertThat(exportJson.get("projects").get(0).get("notes")).hasSize(1);
        assertThat(exportJson.get("reminders")).hasSize(1);

        // Tasks CSV export properly quotes comma inside description
        MvcResult csvExport = mockMvc.perform(get("/api/v1/export/tasks.csv").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".csv")))
                .andReturn();
        String csvText = new String(csvExport.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(csvText).contains("\"Coordinate electrical grounding check, panel placement\"");

        // Core ZIP export includes JSON + 6 CSVs + README
        MvcResult zipExport = mockMvc.perform(get("/api/v1/export/core.zip").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString(".zip")))
                .andReturn();

        Set<String> entryNames = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipExport.getResponse().getContentAsByteArray()))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryNames.add(entry.getName());
            }
        }
        assertThat(entryNames).containsExactlyInAnyOrder(
                "lifeos-core.json",
                "inbox_items.csv",
                "ideas.csv",
                "projects.csv",
                "tasks.csv",
                "project_notes.csv",
                "reminders.csv",
                "knowledge_items.csv",
                "README.txt"
        );

        // Audit trail records export actions
        mockMvc.perform(get("/api/v1/audit").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("DATA_EXPORTED"));
    }
}
