package com.newsradar.app.telegram;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/debug/telegram")
public class TelegramDebugController {
    private static final String TELEGRAM_API_BASE = "https://api.telegram.org/bot";

    private final TelegramProperties telegramProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public TelegramDebugController(
            TelegramProperties telegramProperties,
            ObjectMapper objectMapper) {
        this.telegramProperties = telegramProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    @GetMapping
    public TelegramDebugResponse test(
            @RequestParam(value = "text", required = false) String text,
            @RequestParam(value = "chatId", required = false) String chatId) {
        String token = telegramProperties.getBotToken();
        if (token == null || token.isBlank()) {
            return TelegramDebugResponse.failure("Telegram bot token is blank.");
        }

        String message = (text == null || text.isBlank())
                ? "NewsRadar test " + OffsetDateTime.now()
                : text.trim();
        String targetChatId = (chatId == null || chatId.isBlank())
                ? telegramProperties.getDefaultChatId()
                : chatId.trim();

        if (targetChatId == null || targetChatId.isBlank()) {
            return TelegramDebugResponse.failure("Telegram chatId is blank.");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("chat_id", targetChatId);
        payload.put("text", message);
        payload.put("parse_mode", "HTML");

        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(TELEGRAM_API_BASE + token + "/sendMessage"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return TelegramDebugResponse.fromResponse(targetChatId, message, response.statusCode(), response.body(), objectMapper);
        } catch (Exception ex) {
            return TelegramDebugResponse.failure("Telegram debug send failed: " + ex.getClass().getSimpleName());
        }
    }

    public record TelegramDebugResponse(
            boolean ok,
            int httpStatus,
            String requestChatId,
            String requestMessage,
            Integer errorCode,
            String description,
            Long messageId,
            String responseChatId,
            String responseChatTitle,
            String responseChatUsername,
            String responseChatType,
            JsonNode telegramResponse) {

        static TelegramDebugResponse failure(String description) {
            return new TelegramDebugResponse(
                    false,
                    0,
                    null,
                    null,
                    null,
                    description,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);
        }

        static TelegramDebugResponse fromResponse(
                String requestChatId,
                String requestMessage,
                int httpStatus,
                String responseBody,
                ObjectMapper objectMapper) {
            boolean ok = false;
            Integer errorCode = null;
            String description = null;
            Long messageId = null;
            String responseChatId = null;
            String responseChatTitle = null;
            String responseChatUsername = null;
            String responseChatType = null;
            JsonNode telegramResponse = null;

            try {
                telegramResponse = objectMapper.readTree(responseBody);
                ok = telegramResponse.path("ok").asBoolean(false);
                if (telegramResponse.has("error_code")) {
                    errorCode = telegramResponse.path("error_code").isNumber()
                            ? telegramResponse.path("error_code").asInt()
                            : null;
                }
                description = telegramResponse.path("description").isTextual()
                        ? telegramResponse.path("description").asText()
                        : null;
                JsonNode result = telegramResponse.path("result");
                if (!result.isMissingNode()) {
                    if (result.path("message_id").isNumber()) {
                        messageId = result.path("message_id").asLong();
                    }
                    JsonNode chat = result.path("chat");
                    if (!chat.isMissingNode()) {
                        JsonNode chatIdNode = chat.get("id");
                        if (chatIdNode != null) {
                            responseChatId = chatIdNode.isNumber() ? String.valueOf(chatIdNode.asLong()) : chatIdNode.asText();
                        }
                        responseChatTitle = chat.path("title").isTextual() ? chat.path("title").asText() : null;
                        responseChatUsername = chat.path("username").isTextual() ? chat.path("username").asText() : null;
                        responseChatType = chat.path("type").isTextual() ? chat.path("type").asText() : null;
                    }
                }
            } catch (Exception ignored) {
                description = "Unable to parse Telegram response body.";
            }

            return new TelegramDebugResponse(
                    ok,
                    httpStatus,
                    requestChatId,
                    requestMessage,
                    errorCode,
                    description,
                    messageId,
                    responseChatId,
                    responseChatTitle,
                    responseChatUsername,
                    responseChatType,
                    telegramResponse);
        }
    }
}
