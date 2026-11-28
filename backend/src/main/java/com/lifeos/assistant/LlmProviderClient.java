package com.lifeos.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.assistant.domain.AssistantEnums.AssistantActionType;
import com.lifeos.assistant.domain.AssistantEnums.AssistantProvider;
import com.lifeos.shared.web.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Unified HTTP client for Google Gemini, OpenAI-compatible APIs, and local Ollama models.
 */
@Component
public class LlmProviderClient {

    public record LlmAction(AssistantActionType actionType, String summary, Map<String, Object> payload) {}
    public record LlmStructuredReply(String reply, List<LlmAction> actions, String modelLabel) {}

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public LlmProviderClient(RestClient.Builder builder, ObjectMapper objectMapper) {
        this.restClient = builder.build();
        this.objectMapper = objectMapper;
    }

    public LlmStructuredReply generate(
            AssistantProvider provider,
            String modelName,
            String baseUrl,
            String apiKey,
            String systemPrompt,
            String userPrompt) {
        String model = resolveDefaultModel(provider, modelName);
        String rawJson = switch (provider) {
            case GEMINI -> callGemini(model, baseUrl, apiKey, systemPrompt, userPrompt);
            case OPENAI_COMPATIBLE -> callOpenAi(model, baseUrl, apiKey, systemPrompt, userPrompt);
            case OLLAMA -> callOllama(model, baseUrl, systemPrompt, userPrompt);
            case LOCAL_GROUNDED -> throw new IllegalStateException("LOCAL_GROUNDED does not call external LLM");
        };
        return parseStructuredJson(rawJson, provider.name() + ":" + model);
    }

    public String testConnection(AssistantProvider provider, String modelName, String baseUrl, String apiKey) {
        LlmStructuredReply reply = generate(
                provider,
                modelName,
                baseUrl,
                apiKey,
                "Reply strictly with JSON: {\"reply\": \"LifeOS AI connection verified.\", \"actions\": []}",
                "Ping"
        );
        return reply.reply();
    }

    private String callGemini(String model, String baseUrl, String apiKey, String systemPrompt, String userPrompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Gemini API key is required.");
        }
        String root = (baseUrl != null && !baseUrl.isBlank())
                ? stripTrailingSlash(baseUrl)
                : "https://generativelanguage.googleapis.com";
        String url = root + "/v1beta/models/" + model + ":generateContent?key=" + apiKey;

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0.2)
        );

        JsonNode res = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (res == null || !res.path("candidates").isArray() || res.path("candidates").isEmpty()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Gemini returned an empty response.");
        }
        return res.path("candidates").get(0).path("content").path("parts").get(0).path("text").asText("");
    }

    private String callOpenAi(String model, String baseUrl, String apiKey, String systemPrompt, String userPrompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "API key is required for OpenAI-compatible provider.");
        }
        String root = (baseUrl != null && !baseUrl.isBlank())
                ? stripTrailingSlash(baseUrl)
                : "https://api.openai.com/v1";
        String url = root + "/chat/completions";

        Map<String, Object> body = Map.of(
                "model", model,
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        JsonNode res = restClient.post()
                .uri(url)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (res == null || !res.path("choices").isArray() || res.path("choices").isEmpty()) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "OpenAI-compatible endpoint returned an empty response.");
        }
        return res.path("choices").get(0).path("message").path("content").asText("");
    }

    private String callOllama(String model, String baseUrl, String systemPrompt, String userPrompt) {
        String root = (baseUrl != null && !baseUrl.isBlank())
                ? stripTrailingSlash(baseUrl)
                : "http://localhost:11434";
        String url = root + "/api/chat";

        Map<String, Object> body = Map.of(
                "model", model,
                "stream", false,
                "format", "json",
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        JsonNode res = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);

        if (res == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Ollama returned an empty response.");
        }
        return res.path("message").path("content").asText("");
    }

    LlmStructuredReply parseStructuredJson(String rawText, String modelLabel) {
        String cleaned = stripJsonFences(rawText);
        try {
            JsonNode root = objectMapper.readTree(cleaned);
            String reply = root.path("reply").asText("").trim();
            if (reply.isEmpty()) {
                reply = cleaned;
            }
            List<LlmAction> actions = new ArrayList<>();
            JsonNode actionsNode = root.path("actions");
            if (actionsNode.isArray()) {
                for (JsonNode node : actionsNode) {
                    String typeStr = node.path("actionType").asText("").trim().toUpperCase();
                    if (typeStr.isEmpty()) continue;
                    try {
                        AssistantActionType actionType = AssistantActionType.valueOf(typeStr);
                        String summary = node.path("summary").asText(typeStr);
                        Map<String, Object> payload = new LinkedHashMap<>();
                        if (node.has("payload") && node.get("payload").isObject()) {
                            node.get("payload").fields().forEachRemaining(e -> payload.put(e.getKey(), jsonToJava(e.getValue())));
                        }
                        actions.add(new LlmAction(actionType, summary, payload));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            return new LlmStructuredReply(reply, actions, modelLabel);
        } catch (Exception ex) {
            return new LlmStructuredReply(cleaned.isEmpty() ? "Done." : cleaned, List.of(), modelLabel);
        }
    }

    private static Object jsonToJava(JsonNode n) {
        if (n.isNumber()) return n.decimalValue();
        if (n.isBoolean()) return n.booleanValue();
        if (n.isNull()) return null;
        return n.asText();
    }

    private static String stripJsonFences(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.startsWith("```")) {
            int firstNl = t.indexOf('\n');
            if (firstNl > 0) {
                t = t.substring(firstNl + 1);
            }
            if (t.endsWith("```")) {
                t = t.substring(0, t.length() - 3);
            }
        }
        return t.trim();
    }

    private static String stripTrailingSlash(String url) {
        String t = url.trim();
        return t.endsWith("/") ? t.substring(0, t.length() - 1) : t;
    }

    public static String resolveDefaultModel(AssistantProvider provider, String configured) {
        if (configured != null && !configured.isBlank()) {
            return configured.trim();
        }
        return switch (provider) {
            case GEMINI -> "gemini-2.5-flash";
            case OPENAI_COMPATIBLE -> "gpt-4o-mini";
            case OLLAMA -> "llama3.2";
            case LOCAL_GROUNDED -> "local-grounded";
        };
    }
}
