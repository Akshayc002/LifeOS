package com.lifeos.integrations;

import com.fasterxml.jackson.databind.JsonNode;
import com.lifeos.integrations.GitHubIntegrationClient.ExternalWriteResult;
import com.lifeos.shared.web.ApiException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Official Google OAuth 2.0, Calendar, Gmail, and Drive REST client.
 */
@Component
public class GoogleIntegrationClient {

    public record TokenResponse(String accessToken, String refreshToken, long expiresInSeconds, String scope) {}

    public record GoogleSyncItem(
            String itemKind,
            String externalId,
            String title,
            String subtitle,
            String externalUrl,
            Instant occurredAt,
            Map<String, Object> metadata
    ) {}

    private final IntegrationProperties properties;
    private final RestClient apiClient;
    private final RestClient gmailClient;
    private final RestClient oauthClient;

    @Autowired
    public GoogleIntegrationClient(IntegrationProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.apiClient = builder.baseUrl(properties.getGoogle().getApiBaseUrl()).build();
        this.gmailClient = builder.baseUrl(properties.getGoogle().getGmailBaseUrl()).build();
        this.oauthClient = builder.build();
    }

    public String buildAuthorizationUrl(String state, List<String> scopes) {
        String scopeParam = String.join(" ", scopes);
        return properties.getGoogle().getAuthUri()
                + "?client_id=" + enc(properties.getGoogle().getClientId())
                + "&redirect_uri=" + enc(properties.getGoogle().getRedirectUri())
                + "&response_type=code"
                + "&access_type=offline"
                + "&prompt=consent"
                + "&scope=" + enc(scopeParam)
                + "&state=" + enc(state);
    }

    public TokenResponse exchangeCode(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", properties.getGoogle().getClientId());
        form.add("client_secret", properties.getGoogle().getClientSecret());
        form.add("redirect_uri", properties.getGoogle().getRedirectUri());
        form.add("grant_type", "authorization_code");
        return postTokenForm(form);
    }

    public TokenResponse refreshAccessToken(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("refresh_token", refreshToken);
        form.add("client_id", properties.getGoogle().getClientId());
        form.add("client_secret", properties.getGoogle().getClientSecret());
        form.add("grant_type", "refresh_token");
        return postTokenForm(form);
    }

    public void revokeToken(String token) {
        if (token == null || token.isBlank()) return;
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("token", token);
            oauthClient.post()
                    .uri(properties.getGoogle().getRevokeUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ignored) {
            // Revocation best-effort when token is already expired/revoked
        }
    }

    public List<GoogleSyncItem> syncCalendarEvents(String accessToken) {
        List<GoogleSyncItem> items = new ArrayList<>();
        String timeMin = Instant.now().minusSeconds(86400L * 7).toString();
        JsonNode root = apiClient.get()
                .uri("/calendar/v3/calendars/primary/events?singleEvents=true&orderBy=startTime&maxResults=15&timeMin={min}", timeMin)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(JsonNode.class);
        if (root != null && root.path("items").isArray()) {
            for (JsonNode ev : root.path("items")) {
                String startRaw = ev.path("start").path("dateTime").asText(ev.path("start").path("date").asText(""));
                items.add(new GoogleSyncItem(
                        "CALENDAR_EVENT",
                        ev.path("id").asText(),
                        ev.path("summary").asText("(No title)"),
                        startRaw,
                        ev.path("htmlLink").asText(null),
                        parseInstant(ev.path("start").path("dateTime").asText(null)),
                        Map.of("status", ev.path("status").asText("confirmed"))
                ));
            }
        }
        return items;
    }

    public List<GoogleSyncItem> syncGmailMessages(String accessToken) {
        List<GoogleSyncItem> items = new ArrayList<>();
        JsonNode list = gmailClient.get()
                .uri("/gmail/v1/users/me/messages?maxResults=10")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(JsonNode.class);
        if (list != null && list.path("messages").isArray()) {
            for (JsonNode msgRef : list.path("messages")) {
                String id = msgRef.path("id").asText();
                JsonNode msg = gmailClient.get()
                        .uri("/gmail/v1/users/me/messages/{id}?format=metadata&metadataHeaders=Subject&metadataHeaders=From", id)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .retrieve()
                        .body(JsonNode.class);
                String subject = "Email message";
                String from = "";
                if (msg != null && msg.path("payload").path("headers").isArray()) {
                    for (JsonNode h : msg.path("payload").path("headers")) {
                        if ("Subject".equalsIgnoreCase(h.path("name").asText())) subject = h.path("value").asText();
                        if ("From".equalsIgnoreCase(h.path("name").asText())) from = h.path("value").asText();
                    }
                }
                items.add(new GoogleSyncItem(
                        "GMAIL_MESSAGE",
                        id,
                        subject,
                        from,
                        "https://mail.google.com/mail/u/0/#inbox/" + id,
                        null,
                        Map.of("snippet", msg != null ? msg.path("snippet").asText("") : "")
                ));
            }
        }
        return items;
    }

    public List<GoogleSyncItem> syncDriveFiles(String accessToken) {
        List<GoogleSyncItem> items = new ArrayList<>();
        JsonNode root = apiClient.get()
                .uri("/drive/v3/files?pageSize=15&fields=files(id,name,mimeType,modifiedTime,webViewLink)")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .retrieve()
                .body(JsonNode.class);
        if (root != null && root.path("files").isArray()) {
            for (JsonNode f : root.path("files")) {
                items.add(new GoogleSyncItem(
                        "DRIVE_FILE",
                        f.path("id").asText(),
                        f.path("name").asText("Drive File"),
                        f.path("mimeType").asText(""),
                        f.path("webViewLink").asText(null),
                        parseInstant(f.path("modifiedTime").asText(null)),
                        Map.of("mimeType", f.path("mimeType").asText(""))
                ));
            }
        }
        return items;
    }

    public ExternalWriteResult createCalendarEvent(String accessToken, Map<String, Object> payload) {
        JsonNode created = apiClient.post()
                .uri("/calendar/v3/calendars/primary/events")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(JsonNode.class);
        return new ExternalWriteResult(
                created != null ? created.path("id").asText() : null,
                created != null ? created.path("htmlLink").asText(null) : null
        );
    }

    public ExternalWriteResult createGmailDraft(String accessToken, String rawBase64Url) {
        JsonNode created = gmailClient.post()
                .uri("/gmail/v1/users/me/drafts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", Map.of("raw", rawBase64Url)))
                .retrieve()
                .body(JsonNode.class);
        String id = created != null ? created.path("id").asText() : null;
        return new ExternalWriteResult(id, "https://mail.google.com/mail/u/0/#drafts");
    }

    public ExternalWriteResult uploadBackupToDrive(String accessToken, String filename, byte[] jsonBytes) {
        String boundary = "lifeos_backup_" + System.currentTimeMillis();
        String metadataJson = "{\"name\":\"" + filename.replace("\"", "") + "\",\"mimeType\":\"application/json\"}";
        String part1 = "--" + boundary + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n" + metadataJson + "\r\n";
        String part2 = "--" + boundary + "\r\nContent-Type: application/json\r\n\r\n";
        String end = "\r\n--" + boundary + "--\r\n";

        byte[] p1 = part1.getBytes(StandardCharsets.UTF_8);
        byte[] p2 = part2.getBytes(StandardCharsets.UTF_8);
        byte[] p3 = end.getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[p1.length + p2.length + jsonBytes.length + p3.length];
        System.arraycopy(p1, 0, body, 0, p1.length);
        System.arraycopy(p2, 0, body, p1.length, p2.length);
        System.arraycopy(jsonBytes, 0, body, p1.length + p2.length, jsonBytes.length);
        System.arraycopy(p3, 0, body, p1.length + p2.length + jsonBytes.length, p3.length);

        JsonNode created = apiClient.post()
                .uri("/upload/drive/v3/files?uploadType=multipart&fields=id,webViewLink")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.parseMediaType("multipart/related; boundary=" + boundary))
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        return new ExternalWriteResult(
                created != null ? created.path("id").asText() : null,
                created != null ? created.path("webViewLink").asText(null) : null
        );
    }

    private TokenResponse postTokenForm(MultiValueMap<String, String> form) {
        try {
            JsonNode res = oauthClient.post()
                    .uri(properties.getGoogle().getTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
            if (res == null || !res.hasNonNull("access_token")) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "Google OAuth token response missing access_token.");
            }
            return new TokenResponse(
                    res.get("access_token").asText(),
                    res.path("refresh_token").asText(null),
                    res.path("expires_in").asLong(3600),
                    res.path("scope").asText("")
            );
        } catch (HttpClientErrorException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Google OAuth token exchange failed: HTTP " + ex.getStatusCode().value());
        }
    }

    private static String enc(String val) {
        return URLEncoder.encode(val == null ? "" : val, StandardCharsets.UTF_8);
    }

    private static Instant parseInstant(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Instant.parse(raw);
        } catch (Exception ex) {
            return null;
        }
    }
}
