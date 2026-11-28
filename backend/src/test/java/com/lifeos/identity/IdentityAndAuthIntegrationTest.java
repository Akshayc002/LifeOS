package com.lifeos.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.lifeos.AbstractIntegrationTest;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class IdentityAndAuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserPreferenceRepository preferenceRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private AuthRateLimiter rateLimiter;

    @BeforeEach
    void cleanDatabase() {
        auditEventRepository.deleteAll();
        preferenceRepository.deleteAll();
        userRepository.deleteAll();
        rateLimiter.reset("login:127.0.0.1");
        rateLimiter.reset("bootstrap:127.0.0.1");
    }

    private Cookie fetchXsrfCookie() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/status"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();
        Cookie xsrf = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        return xsrf;
    }

    @Test
    void bootstrapCreatesSingleOwnerWithDefaultsAndBlocksSecondAttempt() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        // Missing CSRF token must be rejected
        mockMvc.perform(post("/api/v1/auth/bootstrap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "akshay@example.com",
                                  "displayName": "Akshay",
                                  "password": "StrongPassword!123"
                                }
                                """))
                .andExpect(status().isForbidden());

        MvcResult bootstrapResult = mockMvc.perform(post("/api/v1/auth/bootstrap")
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
                .andExpect(jsonPath("$.email").value("akshay@example.com"))
                .andExpect(jsonPath("$.displayName").value("Akshay"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) bootstrapResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        // Preferences initialized to INR and Asia/Kolkata
        mockMvc.perform(get("/api/v1/settings/preferences").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultCurrency").value("INR"))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.theme").value("system"));

        // Second bootstrap attempt is rejected with 409 Conflict
        mockMvc.perform(post("/api/v1/auth/bootstrap")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "other@example.com",
                                  "displayName": "Other",
                                  "password": "AnotherStrongPassword!1"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void loginUpdatePreferencesAuditAndLogoutLifecycle() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        // Bootstrap owner first
        mockMvc.perform(post("/api/v1/auth/bootstrap")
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
                .andExpect(status().isCreated());

        // Unauthenticated protected requests return 401
        mockMvc.perform(get("/api/v1/settings/preferences"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/audit"))
                .andExpect(status().isUnauthorized());

        // Login with valid credentials
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "akshay@example.com",
                                  "password": "StrongPassword!123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("akshay@example.com"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        // Update preferences with valid values
        mockMvc.perform(put("/api/v1/settings/preferences")
                        .session(session)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "defaultCurrency": "USD",
                                  "timezone": "UTC",
                                  "theme": "dark"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.defaultCurrency").value("USD"))
                .andExpect(jsonPath("$.timezone").value("UTC"))
                .andExpect(jsonPath("$.theme").value("dark"));

        // Invalid timezone rejected
        mockMvc.perform(put("/api/v1/settings/preferences")
                        .session(session)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "defaultCurrency": "INR",
                                  "timezone": "Mars/Olympus",
                                  "theme": "light"
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Audit events include bootstrap, login, and preferences update
        mockMvc.perform(get("/api/v1/audit").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(3));

        // Logout invalidates session
        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedInvalidLoginsAreRateLimited() throws Exception {
        Cookie xsrf = fetchXsrfCookie();

        mockMvc.perform(post("/api/v1/auth/bootstrap")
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
                .andExpect(status().isCreated());

        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .cookie(xsrf)
                            .header("X-XSRF-TOKEN", xsrf.getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "email": "akshay@example.com",
                                      "password": "WrongPassword!123"
                                    }
                                    """))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "akshay@example.com",
                                  "password": "StrongPassword!123"
                                }
                                """))
                .andExpect(status().isTooManyRequests());
    }
}
