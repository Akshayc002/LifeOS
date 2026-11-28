package com.lifeos.integrations;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "lifeos.integrations")
public class IntegrationProperties {

    private String encryptionKey = "lifeos-local-dev-integration-key-change-in-prod";
    private String frontendRedirectUrl = "http://localhost:5173/integrations";
    private Google google = new Google();
    private Github github = new Github();

    public String getEncryptionKey() { return encryptionKey; }
    public void setEncryptionKey(String encryptionKey) { this.encryptionKey = encryptionKey; }
    public String getFrontendRedirectUrl() { return frontendRedirectUrl; }
    public void setFrontendRedirectUrl(String frontendRedirectUrl) { this.frontendRedirectUrl = frontendRedirectUrl; }
    public Google getGoogle() { return google; }
    public void setGoogle(Google google) { this.google = google; }
    public Github getGithub() { return github; }
    public void setGithub(Github github) { this.github = github; }

    public static class Google {
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "http://localhost:8080/api/v1/integrations/google/callback";
        private String authUri = "https://accounts.google.com/o/oauth2/v2/auth";
        private String tokenUri = "https://oauth2.googleapis.com/token";
        private String revokeUri = "https://oauth2.googleapis.com/revoke";
        private String apiBaseUrl = "https://www.googleapis.com";
        private String gmailBaseUrl = "https://gmail.googleapis.com";

        public boolean isConfigured() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }

        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getClientSecret() { return clientSecret; }
        public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
        public String getRedirectUri() { return redirectUri; }
        public void setRedirectUri(String redirectUri) { this.redirectUri = redirectUri; }
        public String getAuthUri() { return authUri; }
        public void setAuthUri(String authUri) { this.authUri = authUri; }
        public String getTokenUri() { return tokenUri; }
        public void setTokenUri(String tokenUri) { this.tokenUri = tokenUri; }
        public String getRevokeUri() { return revokeUri; }
        public void setRevokeUri(String revokeUri) { this.revokeUri = revokeUri; }
        public String getApiBaseUrl() { return apiBaseUrl; }
        public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }
        public String getGmailBaseUrl() { return gmailBaseUrl; }
        public void setGmailBaseUrl(String gmailBaseUrl) { this.gmailBaseUrl = gmailBaseUrl; }
    }

    public static class Github {
        private String apiBaseUrl = "https://api.github.com";

        public String getApiBaseUrl() { return apiBaseUrl; }
        public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }
    }
}
