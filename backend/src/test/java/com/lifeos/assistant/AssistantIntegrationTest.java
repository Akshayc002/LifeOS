package com.lifeos.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.AbstractIntegrationTest;
import com.lifeos.assistant.LlmProviderClient.LlmAction;
import com.lifeos.assistant.LlmProviderClient.LlmStructuredReply;
import com.lifeos.assistant.domain.AssistantEnums.AssistantActionType;
import com.lifeos.assistant.domain.AssistantEnums.AssistantProvider;
import com.lifeos.assistant.domain.AssistantMessageRepository;
import com.lifeos.assistant.domain.AssistantProposalRepository;
import com.lifeos.assistant.domain.AssistantSettingsEntity;
import com.lifeos.assistant.domain.AssistantSettingsRepository;
import com.lifeos.assistant.domain.AssistantThreadRepository;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.finance.domain.FinAccountRepository;
import com.lifeos.finance.domain.FinTransactionRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import com.lifeos.projects.domain.TaskRepository;
import jakarta.servlet.http.Cookie;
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

class AssistantIntegrationTest extends AbstractIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AssistantProposalRepository proposalRepository;
    @Autowired private AssistantMessageRepository messageRepository;
    @Autowired private AssistantThreadRepository threadRepository;
    @Autowired private AssistantSettingsRepository settingsRepository;
    @Autowired private FinTransactionRepository finTransactionRepository;
    @Autowired private FinAccountRepository finAccountRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private UserPreferenceRepository preferenceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthRateLimiter rateLimiter;

    @MockitoBean private LlmProviderClient llmProviderClient;

    private Cookie xsrf;
    private MockHttpSession ownerSession;

    @BeforeEach
    void setupOwner() throws Exception {
        proposalRepository.deleteAll();
        messageRepository.deleteAll();
        threadRepository.deleteAll();
        settingsRepository.deleteAll();
        finTransactionRepository.deleteAll();
        finAccountRepository.deleteAll();
        taskRepository.deleteAll();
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
    void assistantAnswersGroundedBriefingAndRequiresApprovalBeforeWritingTask() throws Exception {
        mockMvc.perform(get("/api/v1/assistant/threads")).andExpect(status().isUnauthorized());

        MvcResult threadRes = mockMvc.perform(post("/api/v1/assistant/threads")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andReturn();
        String threadId = objectMapper.readTree(threadRes.getResponse().getContentAsString()).get("id").asText();

        // 1. Daily briefing query
        mockMvc.perform(post("/api/v1/assistant/threads/" + threadId + "/messages")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"Summarize my day\", \"inputMode\": \"TEXT\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modelMode").value("LOCAL_GROUNDED"))
                .andExpect(jsonPath("$.content").value(org.hamcrest.Matchers.containsString("Daily Overview")));

        // 2. Default autoRunLowRisk=true -> low-risk task auto-executes immediately
        mockMvc.perform(post("/api/v1/assistant/threads/" + threadId + "/messages")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"Create task: Auto run tax prep\", \"inputMode\": \"VOICE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proposals.length()").value(1))
                .andExpect(jsonPath("$.proposals[0].status").value("AUTO_EXECUTED"))
                .andExpect(jsonPath("$.proposals[0].createdEntityType").value("TASK"));

        assertThat(taskRepository.findAll()).hasSize(1);

        // 3. Turn off autoRunLowRisk -> task stays PENDING until explicit /approve
        mockMvc.perform(put("/api/v1/assistant/settings")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"autoRunLowRisk\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autoRunLowRisk").value(false));

        MvcResult propMsg = mockMvc.perform(post("/api/v1/assistant/threads/" + threadId + "/messages")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"Create task: File quarterly tax advance\", \"inputMode\": \"VOICE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proposals.length()").value(1))
                .andExpect(jsonPath("$.proposals[0].status").value("PENDING"))
                .andReturn();

        assertThat(taskRepository.findAll()).hasSize(1);

        JsonNode proposalNode = objectMapper.readTree(propMsg.getResponse().getContentAsString()).get("proposals").get(0);
        String proposalId = proposalNode.get("id").asText();

        mockMvc.perform(post("/api/v1/assistant/proposals/" + proposalId + "/approve")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.createdEntityType").value("TASK"));

        assertThat(taskRepository.findAll()).hasSize(2);
    }

    @Test
    void assistantEncryptsApiKeyRequiresFinanceConfirmationAndSupportsLlmProvider() throws Exception {
        // Create an active finance account first
        mockMvc.perform(post("/api/v1/finance/accounts")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Main Checking\", \"accountType\": \"BANK\", \"currency\": \"INR\", \"openingBalance\": 5000}"))
                .andExpect(status().isCreated());

        // Configure Gemini provider & verify API key is encrypted at rest
        mockMvc.perform(put("/api/v1/assistant/settings")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "provider": "GEMINI",
                                  "modelName": "gemini-2.5-flash",
                                  "apiKey": "secret-gemini-key-123",
                                  "autoRunLowRisk": true,
                                  "voiceRepliesEnabled": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("GEMINI"))
                .andExpect(jsonPath("$.hasApiKey").value(true))
                .andExpect(jsonPath("$.apiKey").doesNotExist());

        AssistantSettingsEntity savedSettings = settingsRepository.findAll().get(0);
        assertThat(savedSettings.getEncryptedApiKey()).isNotBlank();
        assertThat(savedSettings.getEncryptedApiKey()).doesNotContain("secret-gemini-key-123");

        when(llmProviderClient.generate(any(AssistantProvider.class), anyString(), any(), anyString(), anyString(), anyString()))
                .thenReturn(new LlmStructuredReply(
                        "I prepared an expense entry for 250 at Blue Tokai Coffee. Say confirm to record it.",
                        List.of(new LlmAction(
                                AssistantActionType.RECORD_EXPENSE,
                                "Record expense 250 (Blue Tokai Coffee)",
                                Map.of("amount", 250, "merchant", "Blue Tokai Coffee")
                        )),
                        "GEMINI:gemini-2.5-flash"
                ));

        MvcResult threadRes = mockMvc.perform(post("/api/v1/assistant/threads")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andReturn();
        String threadId = objectMapper.readTree(threadRes.getResponse().getContentAsString()).get("id").asText();

        // High-risk finance write stays PENDING even with autoRunLowRisk=true
        mockMvc.perform(post("/api/v1/assistant/threads/" + threadId + "/messages")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"Log expense 250 for Blue Tokai Coffee\", \"inputMode\": \"VOICE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modelMode").value("GEMINI:gemini-2.5-flash"))
                .andExpect(jsonPath("$.proposals[0].status").value("PENDING"))
                .andExpect(jsonPath("$.proposals[0].actionType").value("RECORD_EXPENSE"));

        assertThat(finTransactionRepository.findAll()).isEmpty();

        // Voice confirmation ("confirm") executes the pending finance proposal
        mockMvc.perform(post("/api/v1/assistant/threads/" + threadId + "/messages")
                        .session(ownerSession).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\": \"confirm\", \"inputMode\": \"VOICE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.proposals[0].status").value("APPROVED"))
                .andExpect(jsonPath("$.proposals[0].createdEntityType").value("TRANSACTION"));

        assertThat(finTransactionRepository.findAll()).hasSize(1);
    }
}
