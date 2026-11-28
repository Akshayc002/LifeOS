package com.lifeos.integrations;

import com.fasterxml.jackson.databind.JsonNode;
import com.lifeos.shared.web.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Official GitHub REST API client using Bearer token authentication.
 */
@Component
public class GitHubIntegrationClient {

    public record GithubProfile(String login, String scopes) {}

    public record GithubSyncItem(
            String itemKind,
            String externalId,
            String title,
            String subtitle,
            String externalUrl,
            Instant occurredAt,
            Map<String, Object> metadata
    ) {}

    public record ExternalWriteResult(String externalId, String externalUrl) {}

    private final RestClient restClient;

    @Autowired
    public GitHubIntegrationClient(IntegrationProperties properties, RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl(properties.getGithub().getApiBaseUrl())
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    public GithubProfile verifyToken(String token) {
        try {
            ResponseEntity<JsonNode> res = restClient.get()
                    .uri("/user")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .toEntity(JsonNode.class);
            JsonNode body = res.getBody();
            String login = body != null && body.hasNonNull("login") ? body.get("login").asText() : "github-user";
            String scopes = res.getHeaders().getFirst("X-OAuth-Scopes");
            return new GithubProfile(login, scopes != null ? scopes : "fine-grained-token");
        } catch (HttpClientErrorException.Unauthorized ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "GitHub token was rejected or revoked.");
        } catch (HttpClientErrorException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "GitHub verification failed: HTTP " + ex.getStatusCode().value());
        }
    }

    public List<GithubSyncItem> syncRepositoriesAndIssues(String token) {
        List<GithubSyncItem> items = new ArrayList<>();
        try {
            JsonNode repos = restClient.get()
                    .uri("/user/repos?sort=updated&per_page=15")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(JsonNode.class);
            if (repos != null && repos.isArray()) {
                for (JsonNode r : repos) {
                    String fullName = r.path("full_name").asText("");
                    String desc = r.path("description").isNull() ? "" : r.path("description").asText("");
                    String lang = r.path("language").isNull() ? "" : r.path("language").asText("");
                    Instant updatedAt = parseInstant(r.path("updated_at").asText(null));
                    items.add(new GithubSyncItem(
                            "GITHUB_REPO",
                            r.path("id").asText(fullName),
                            fullName,
                            (lang.isEmpty() ? "" : lang + " · ") + desc,
                            r.path("html_url").asText(null),
                            updatedAt,
                            Map.of("private", r.path("private").asBoolean(false), "stars", r.path("stargazers_count").asInt(0))
                    ));
                }
            }

            JsonNode issues = restClient.get()
                    .uri("/issues?filter=all&state=open&per_page=15")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(JsonNode.class);
            if (issues != null && issues.isArray()) {
                for (JsonNode iss : issues) {
                    boolean isPr = iss.has("pull_request");
                    String repoName = iss.path("repository").path("full_name").asText("");
                    items.add(new GithubSyncItem(
                            isPr ? "GITHUB_PR" : "GITHUB_ISSUE",
                            iss.path("id").asText(),
                            iss.path("title").asText("Untitled"),
                            (repoName.isEmpty() ? "" : repoName + " · ") + "#" + iss.path("number").asInt(),
                            iss.path("html_url").asText(null),
                            parseInstant(iss.path("updated_at").asText(null)),
                            Map.of("state", iss.path("state").asText("open"), "number", iss.path("number").asInt())
                    ));
                }
            }
            return items;
        } catch (HttpClientErrorException.Unauthorized ex) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "GitHub access token expired or revoked.");
        } catch (HttpClientErrorException.Forbidden | HttpClientErrorException.TooManyRequests ex) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "GitHub API rate limit or permission error.");
        }
    }

    public ExternalWriteResult createIssue(String token, String repoFullName, String title, String body) {
        if (repoFullName == null || !repoFullName.contains("/")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Repository must be in 'owner/repo' format.");
        }
        String[] parts = repoFullName.trim().split("/", 2);
        try {
            JsonNode created = restClient.post()
                    .uri("/repos/{owner}/{repo}/issues", parts[0], parts[1])
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("title", title, "body", body == null ? "" : body))
                    .retrieve()
                    .body(JsonNode.class);
            return new ExternalWriteResult(
                    created != null ? created.path("id").asText() : null,
                    created != null ? created.path("html_url").asText(null) : null
            );
        } catch (HttpClientErrorException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "GitHub issue creation failed: HTTP " + ex.getStatusCode().value());
        }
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
