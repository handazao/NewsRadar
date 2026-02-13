package com.newsradar.app.telegram;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class TelegramMessageSender {
    private static final Logger log = LoggerFactory.getLogger(TelegramMessageSender.class);
    private static final String TELEGRAM_API_BASE = "https://api.telegram.org/bot";

    private final TelegramProperties properties;
    private final RestClient restClient;

    public TelegramMessageSender(TelegramProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
                .baseUrl(TELEGRAM_API_BASE + properties.getBotToken())
                .build();
    }

    public boolean sendToDefaultChat(String text) {
        return sendToChat(properties.getDefaultChatId(), text);
    }

    public boolean sendToChat(String chatId, String text) {
        if (properties.getBotToken() == null || properties.getBotToken().isBlank()) {
            log.warn("Telegram bot token is blank; cannot send message.");
            return false;
        }
        if (chatId == null || chatId.isBlank()) {
            log.warn("Telegram chatId is blank; skipping send.");
            return false;
        }
        if (text == null || text.isBlank()) {
            log.warn("Telegram message text is blank; skipping send.");
            return false;
        }

        String safeText = escapeHtml(text);
        TelegramSendRequest payload = new TelegramSendRequest(chatId, safeText, "HTML");

        try {
            restClient.post()
                    .uri("/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            log.error("Failed to send Telegram message to chat {}", chatId, e);
            return false;
        }
    }

    private record TelegramSendRequest(
            @JsonProperty("chat_id") String chatId,
            @JsonProperty("text") String text,
            @JsonProperty("parse_mode") String parseMode) {
    }

    private String escapeHtml(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        // Telegram HTML parse mode requires escaping special characters.
        return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
