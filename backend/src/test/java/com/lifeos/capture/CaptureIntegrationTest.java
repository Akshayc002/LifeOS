package com.lifeos.capture;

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
import com.lifeos.identity.domain.UserEntity;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class CaptureIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InboxItemRepository inboxItemRepository;

    @Autowired
    private EntityTagRepository entityTagRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private UserPreferenceRepository preferenceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthRateLimiter rateLimiter;

    private Cookie xsrf;
    private MockHttpSession ownerSession;

    @BeforeEach
    void setupOwner() throws Exception {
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
    void captureFilterClassifyTagDuplicateDetectAndDeleteLifecycle() throws Exception {
        // Unauthenticated requests are rejected
        mockMvc.perform(get("/api/v1/capture/inbox")).andExpect(status().isUnauthorized());

        // 1. Capture an unclassified item with tags
        MvcResult firstCreate = mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rawContent": "Build a personal finance CSV importer",
                                  "tags": ["Finance", "lifeos", "finance"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.captureType").value("UNCLASSIFIED"))
                .andExpect(jsonPath("$.status").value("INBOX"))
                .andExpect(jsonPath("$.tags.length()").value(2))
                .andReturn();

        String firstId = objectMapper.readTree(firstCreate.getResponse().getContentAsString()).get("id").asText();

        // 2. Capture a URL without specifying captureType -> auto-detected as LINK
        mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Spring Security CSRF",
                                  "rawContent": "https://docs.spring.io/csrf/"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.captureType").value("LINK"))
                .andExpect(jsonPath("$.normalizedUrl").value("https://docs.spring.io/csrf"))
                .andExpect(jsonPath("$.duplicateMatches.length()").value(0));

        // 3. Capture duplicate URL -> warns with duplicateMatches without blocking
        mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rawContent": "Check this later",
                                  "captureType": "LINK",
                                  "sourceUrl": "HTTPS://DOCS.SPRING.IO/csrf"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicateMatches.length()").value(1));

        // 4. Reject unsafe javascript: URL
        mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rawContent": "bad link",
                                  "captureType": "LINK",
                                  "sourceUrl": "javascript:alert(1)"
                                }
                                """))
                .andExpect(status().isBadRequest());

        // 5. Filter by tag & status
        mockMvc.perform(get("/api/v1/capture/inbox?status=INBOX&tag=FINANCE").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(firstId));

        // 6. Classify and archive first item while preserving rawContent
        mockMvc.perform(patch("/api/v1/capture/inbox/" + firstId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Finance CSV Importer Idea",
                                  "captureType": "IDEA",
                                  "status": "ARCHIVED",
                                  "tags": ["finance", "v1"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Finance CSV Importer Idea"))
                .andExpect(jsonPath("$.rawContent").value("Build a personal finance CSV importer"))
                .andExpect(jsonPath("$.captureType").value("IDEA"))
                .andExpect(jsonPath("$.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.tags.length()").value(2));

        // 7. Tags endpoint lists normalized tags
        mockMvc.perform(get("/api/v1/tags").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // 8. Summary endpoint reflects INBOX vs ARCHIVED counts
        mockMvc.perform(get("/api/v1/capture/inbox/summary").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inboxCount").value(2))
                .andExpect(jsonPath("$.archivedCount").value(1));

        // 9. Delete item + verify audit event
        mockMvc.perform(delete("/api/v1/capture/inbox/" + firstId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/capture/inbox?status=ARCHIVED").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));

        MvcResult auditRes = mockMvc.perform(get("/api/v1/audit").session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode auditJson = objectMapper.readTree(auditRes.getResponse().getContentAsString());
        assertThat(auditJson.get("content").get(0).get("action").asText()).isEqualTo("INBOX_ITEM_DELETED");
    }

    @Test
    void enforcesOwnerIsolationAcrossUsers() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "rawContent": "Owner private note"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String itemId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asText();

        // Simulate a second user in DB and log in as second user
        UserEntity secondUser = new UserEntity(
                UUID.randomUUID(),
                "second@example.com",
                "Second",
                passwordEncoder.encode("SecondPassword!123"),
                true,
                Instant.now(),
                Instant.now()
        );
        userRepository.save(secondUser);

        MvcResult secondLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "second@example.com",
                                  "password": "SecondPassword!123"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession secondSession = (MockHttpSession) secondLogin.getRequest().getSession(false);

        mockMvc.perform(patch("/api/v1/capture/inbox/" + itemId)
                        .session(secondSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Hijack\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/capture/inbox/" + itemId)
                        .session(secondSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNotFound());
    }
}
