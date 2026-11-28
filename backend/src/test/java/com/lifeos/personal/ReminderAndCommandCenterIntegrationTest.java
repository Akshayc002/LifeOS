package com.lifeos.personal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class ReminderAndCommandCenterIntegrationTest extends AbstractIntegrationTest {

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
    void recurringReminderSchedulesNextOccurrenceAndFeedsCommandCenter() throws Exception {
        mockMvc.perform(get("/api/v1/reminders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/command-center")).andExpect(status().isUnauthorized());

        Instant pastReminder = Instant.now().minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.MILLIS);
        Instant upcomingReminder = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MILLIS);

        // 1. Create recurring daily reminder (overdue) and one upcoming reminder
        MvcResult remRes = mockMvc.perform(post("/api/v1/reminders")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Pay Electricity Bill",
                                  "notes": "BESCOM portal",
                                  "remindAt": "%s",
                                  "recurrence": "DAILY"
                                }
                                """.formatted(pastReminder.toString())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.recurrence").value("DAILY"))
                .andReturn();
        String recurringId = objectMapper.readTree(remRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/reminders")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Dentist Checkup",
                                  "remindAt": "%s"
                                }
                                """.formatted(upcomingReminder.toString())))
                .andExpect(status().isCreated());

        // 2. Create overdue task + due-soon-today task + active project + idea
        Instant overdueDue = Instant.now().minus(1, ChronoUnit.DAYS);
        Instant dueInOneHour = Instant.now().plus(30, ChronoUnit.MINUTES);

        mockMvc.perform(post("/api/v1/tasks")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Overdue Task",
                                  "dueAt": "%s"
                                }
                                """.formatted(overdueDue.toString())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/tasks")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Upcoming Task",
                                  "dueAt": "%s"
                                }
                                """.formatted(dueInOneHour.toString())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/projects")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Active Project\", \"status\": \"ACTIVE\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/ideas")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Idea to review\"}"))
                .andExpect(status().isCreated());

        // 3. Verify Command Center aggregates everything cleanly
        mockMvc.perform(get("/api/v1/command-center").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.openTasksCount").value(2))
                .andExpect(jsonPath("$.ideasAwaitingReviewCount").value(1))
                .andExpect(jsonPath("$.overdueTasks.length()").value(1))
                .andExpect(jsonPath("$.overdueReminders.length()").value(1))
                .andExpect(jsonPath("$.upcomingReminders.length()").value(1))
                .andExpect(jsonPath("$.activeProjects.length()").value(1));

        // 4. Complete recurring reminder -> marks DONE and schedules next occurrence
        MvcResult completeRes = mockMvc.perform(patch("/api/v1/reminders/" + recurringId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reminder.status").value("DONE"))
                .andExpect(jsonPath("$.nextOccurrence.status").value("PENDING"))
                .andReturn();

        JsonNode nextNode = objectMapper.readTree(completeRes.getResponse().getContentAsString()).get("nextOccurrence");
        Instant nextRemindAt = Instant.parse(nextNode.get("remindAt").asText());
        assertThat(nextRemindAt).isEqualTo(pastReminder.plus(1, ChronoUnit.DAYS));

        // 5. Delete next occurrence -> audited
        String nextId = nextNode.get("id").asText();
        mockMvc.perform(delete("/api/v1/reminders/" + nextId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());
    }
}
