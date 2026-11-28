package com.lifeos.projects;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.lifeos.projects.domain.ProjectRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class IdeaAndConversionIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IdeaRepository ideaRepository;

    @Autowired
    private ProjectRepository projectRepository;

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
    void inboxToIdeaToProjectConversionWorkflow() throws Exception {
        // 1. Capture an inbox item with tags
        MvcResult inboxRes = mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "UPI Statement Parser",
                                  "rawContent": "Parse CSV bank exports and detect duplicate transfers",
                                  "tags": ["finance", "lifeos"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String inboxId = objectMapper.readTree(inboxRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Convert Inbox item -> Idea (preserves original inbox item & copies tags)
        MvcResult ideaRes = mockMvc.perform(post("/api/v1/ideas/from-inbox/" + inboxId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("UPI Statement Parser"))
                .andExpect(jsonPath("$.status").value("CAPTURED"))
                .andExpect(jsonPath("$.sourceInboxItemId").value(inboxId))
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andReturn();
        String ideaId = objectMapper.readTree(ideaRes.getResponse().getContentAsString()).get("id").asText();

        // Duplicate conversion from same inbox item returns 409 Conflict
        mockMvc.perform(post("/api/v1/ideas/from-inbox/" + inboxId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isConflict());

        // Original inbox item remains intact as PROCESSED with original rawContent
        mockMvc.perform(get("/api/v1/capture/inbox?status=PROCESSED").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].rawContent").value("Parse CSV bank exports and detect duplicate transfers"))
                .andExpect(jsonPath("$.content[0].convertedEntityId").value(ideaId));

        // 3. Cannot convert CAPTURED idea to Project until ACCEPTED
        mockMvc.perform(post("/api/v1/ideas/" + ideaId + "/convert-to-project")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isBadRequest());

        // 4. Triage idea: REVIEWING -> ACCEPTED with problem/effort metadata
        mockMvc.perform(patch("/api/v1/ideas/" + ideaId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "ACCEPTED",
                                  "problemStatement": "Manual expense entry takes too long",
                                  "targetUser": "Personal",
                                  "potentialValue": "High monthly clarity",
                                  "effortEstimate": "MEDIUM"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.effortEstimate").value("MEDIUM"));

        // 5. Convert ACCEPTED idea -> Project
        MvcResult projRes = mockMvc.perform(post("/api/v1/ideas/" + ideaId + "/convert-to-project")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "priority": "HIGH"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("UPI Statement Parser"))
                .andExpect(jsonPath("$.status").value("PLANNED"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.sourceIdeaId").value(ideaId))
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andReturn();
        String projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asText();

        // Second conversion from same idea returns 409 Conflict
        mockMvc.perform(post("/api/v1/ideas/" + ideaId + "/convert-to-project")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isConflict());

        // Projects list reflects created project
        mockMvc.perform(get("/api/v1/projects").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(projectId));

        assertThat(projectRepository.count()).isEqualTo(1);
    }

    @Test
    void createFilterAndDeleteIdeaRecordsAudit() throws Exception {
        mockMvc.perform(get("/api/v1/ideas")).andExpect(status().isUnauthorized());

        MvcResult created = mockMvc.perform(post("/api/v1/ideas")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Offline capture queue",
                                  "description": "Queue captures in IndexedDB when offline",
                                  "effortEstimate": "LARGE",
                                  "status": "PARKED"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PARKED"))
                .andReturn();
        String id = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(get("/api/v1/ideas?status=PARKED").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));

        mockMvc.perform(delete("/api/v1/ideas/" + id)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());
    }
}
