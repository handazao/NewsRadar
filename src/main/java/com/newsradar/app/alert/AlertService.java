package com.newsradar.app.alert;

import com.newsradar.app.rss.RssError;
import com.newsradar.app.telegram.TelegramMessageSender;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AlertService {
    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final int MAX_DETAIL_LINES = 5;

    private final TelegramMessageSender telegramMessageSender;
    private final AlertProperties properties;

    public AlertService(TelegramMessageSender telegramMessageSender, AlertProperties properties) {
        this.telegramMessageSender = telegramMessageSender;
        this.properties = properties;
    }

    public void notifyRssErrors(List<RssError> errors) {
        if (!shouldSend() || !properties.isRssErrorsEnabled()) {
            return;
        }
        if (errors == null || errors.isEmpty()) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("NewsRadar 报警: RSS 拉取失败").append("\n");
        builder.append("失败数量: ").append(errors.size()).append("\n");
        int count = 0;
        for (RssError error : errors) {
            if (error == null) {
                continue;
            }
            builder.append("- ").append(valueOrFallback(error.getSource(), "(unknown source)"));
            String message = error.getMessage();
            if (message != null && !message.isBlank()) {
                builder.append(" | ").append(message.trim());
            }
            builder.append("\n");
            count += 1;
            if (count >= MAX_DETAIL_LINES) {
                break;
            }
        }
        send(builder.toString().trim());
    }

    public void notifyAiFailures(List<AiFailure> failures) {
        if (!shouldSend()) {
            return;
        }
        if (failures == null || failures.isEmpty()) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("NewsRadar 报警: AI 调用失败").append("\n");
        builder.append("失败数量: ").append(failures.size()).append("\n");
        int count = 0;
        for (AiFailure failure : failures) {
            if (failure == null) {
                continue;
            }
            builder.append("- ").append(valueOrFallback(failure.title(), "(untitled)"));
            if (failure.stage() != null && !failure.stage().isBlank()) {
                builder.append(" | stage=").append(failure.stage().trim());
            }
            if (failure.message() != null && !failure.message().isBlank()) {
                builder.append(" | ").append(failure.message().trim());
            }
            if (failure.link() != null && !failure.link().isBlank()) {
                builder.append(" | ").append(failure.link().trim());
            }
            builder.append("\n");
            count += 1;
            if (count >= MAX_DETAIL_LINES) {
                break;
            }
        }
        send(builder.toString().trim());
    }

    private boolean shouldSend() {
        if (!properties.isEnabled()) {
            return false;
        }
        return properties.isTelegramEnabled();
    }

    private void send(String message) {
        boolean ok = telegramMessageSender.sendToDefaultChat(message);
        if (!ok) {
            log.warn("Alert delivery failed.");
        }
    }

    private String valueOrFallback(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }
}
