package com.lifeos.integrations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.AbstractIntegrationTest;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import com.lifeos.integrations.GitHubIntegrationClient.ExternalWriteResult;
import com.lifeos.integrations.GitHubIntegrationClient.GithubProfile;
import com.lifeos.integrations.GitHubIntegrationClient.GithubSyncItem;
import com.lifeos.integrations.domain.IntegrationActionProposalRepository;
import com.lifeos.integrations.domain.IntegrationConnectionEntity;
import com.lifeos.integrations.domain.IntegrationConnectionRepository;
import com.lifeos.integrations.domain.IntegrationEnums.IntegrationProvider;
import com.lifeos.integrations.domain.IntegrationSyncItemRepository;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class IntegrationHubIntegrationTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private GitHubIntegrationClient githubClient;
    @Autowired private IntegrationActionProposalRepository proposalRepository;
    @Autowired private IntegrationSyncItemRepository syncItemRepository;
    @Autowired private IntegrationConnectionRepository connectionRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private UserPreferenceRepository preferenceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthRateLimiter rateLimiter;

    private Cookie xsrf;
    private MockHttpSession ownerSession;

    @BeforeEach
    void setupOwner() throws Exception {
        proposalRepository.deleteAll();
        syncItemRepository.deleteAll();
        connectionRepository.deleteAll();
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
    void githubEncryptedConnectionSyncApprovalProposalsAndDisconnectWork() throws Exception {
        mockMvc.perform(get("/api/v1/integrations")).andExpect(status().isUnauthorized());

        when(githubClient.verifyToken("ghp_plain_pat_secret")).thenReturn(new GithubProfile("akshayc", "repo"));
        when(githubClient.syncRepositoriesAndIssues("ghp_plain_pat_secret")).thenReturn(List.of(
                new GithubSyncItem(
                        "GITHUB_REPO",
                        "repo-1",
                        "akshayc/lifeos",
                        "Java · Personal OS",
                        "https://github.com/akshayc/lifeos",
                        Instant.now(),
                        Map.of("stars", 10)
                )
        ));
        when(githubClient.createIssue("ghp_plain_pat_secret", "akshayc/lifeos", "Add Phase 5", "Build voice assistant"))
                .thenReturn(new ExternalWriteResult("99", "https://github.com/akshayc/lifeos/issues/99"));

        // 1. Connect GitHub -> token must NOT be stored in plaintext
        mockMvc.perform(post("/api/v1/integrations/github/connect")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"personalAccessToken\": \"ghp_plain_pat_secret\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONNECTED"))
                .andExpect(jsonPath("$.accountLabel").value("@akshayc"));

        IntegrationConnectionEntity conn = connectionRepository.findAll().get(0);
        assertThat(conn.getEncryptedAccessToken()).isNotBlank();
        assertThat(conn.getEncryptedAccessToken()).doesNotContain("ghp_plain_pat_secret");

        // 2. Sync repositories & issues
        mockMvc.perform(post("/api/v1/integrations/GITHUB/sync")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("akshayc/lifeos"));

        // 3. Propose external GitHub issue write -> PENDING until explicitly approved
        MvcResult propRes = mockMvc.perform(post("/api/v1/integrations/proposals")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "GITHUB",
                                  "actionType": "CREATE_GITHUB_ISSUE",
                                  "summary": "Create issue in akshayc/lifeos: Add Phase 5",
                                  "payload": {
                                    "repo": "akshayc/lifeos",
                                    "title": "Add Phase 5",
                                    "body": "Build voice assistant"
                                  }
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        String proposalId = objectMapper.readTree(propRes.getResponse().getContentAsString()).get("id").asText();

        // Approve and execute
        mockMvc.perform(post("/api/v1/integrations/proposals/" + proposalId + "/approve")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTED"))
                .andExpect(jsonPath("$.externalUrl").value("https://github.com/akshayc/lifeos/issues/99"));

        // 4. Disconnect wipes token & synced items
        mockMvc.perform(delete("/api/v1/integrations/GITHUB")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());

        assertThat(syncItemRepository.findAll()).isEmpty();
        assertThat(connectionRepository.findByOwnerUserIdAndProvider(conn.getOwnerUserId(), IntegrationProvider.GITHUB)
                .orElseThrow().getEncryptedAccessToken()).isNull();
    }
}
