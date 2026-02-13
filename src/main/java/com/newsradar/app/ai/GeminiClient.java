package com.newsradar.app.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class GeminiClient {
    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient restClient;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;

    public GeminiClient(RestClient.Builder builder, AiProperties properties, ObjectMapper objectMapper) {
        this.restClient = builder.baseUrl("https://generativelanguage.googleapis.com").build();
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public boolean isEnabled() {
        return properties.isEnabled();
    }

    public String generateText(String prompt) {
        if (!isEnabled()) {
            throw new IllegalStateException("Gemini API key not configured");
        }

        String model = normalizeModel(properties.getModel());
        String uri = "/v1beta/models/%s:generateContent?key=%s".formatted(model, properties.getApiKey());

        try {
            String responseBody =
                    restClient
                            .post()
                            .uri(uri)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(buildRequestBody(prompt))
                            .retrieve()
                            .body(String.class);

            return extractText(responseBody);
        } catch (Exception ex) {
            log.warn("Gemini call failed: {}", ex.getMessage());
            throw new IllegalStateException("Gemini call failed", ex);
        }
    }

    private String buildRequestBody(String prompt) {
        try {
            var root = objectMapper.createObjectNode();
            var contents = root.putArray("contents");
            var content = contents.addObject();
            var parts = content.putArray("parts");
            parts.addObject().put("text", prompt);

            var config = root.putObject("generationConfig");
            config.put("temperature", 0.2);
            config.put("maxOutputTokens", 512);

            return objectMapper.writeValueAsString(root);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to build Gemini request", ex);
        }
    }

    private String extractText(String body) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        JsonNode candidates = root.path("candidates");
        if (candidates.isArray() && candidates.size() > 0) {
            JsonNode parts = candidates.get(0).path("content").path("parts");
            if (parts.isArray() && parts.size() > 0) {
                return parts.get(0).path("text").asText("");
            }
        }
        throw new IllegalStateException("Gemini response missing text");
    }

    private String normalizeModel(String model) {
        if (model == null) {
            return "";
        }
        String trimmed = model.trim();
        if (trimmed.startsWith("models/")) {
            return trimmed.substring("models/".length());
        }
        return trimmed;
    }
}
