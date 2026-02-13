package com.newsradar.app.rss;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

@Service
public class RssItemFilter {
    private final RssProperties properties;

    public RssItemFilter(RssProperties properties) {
        this.properties = properties;
    }

    public boolean passesKeywordFilter(RssItem item) {
        String content = buildContent(item);
        String normalized = content.toLowerCase(Locale.ROOT);
        List<String> blacklist = normalize(properties.getFilter().getBlacklist());
        if (containsAny(normalized, blacklist)) {
            return false;
        }
        List<String> whitelist = normalize(properties.getFilter().getWhitelist());
        if (whitelist.isEmpty()) {
            return true;
        }
        return containsAny(normalized, whitelist);
    }

    private List<String> normalize(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String value : values) {
            if (value == null) {
                continue;
            }
            String trimmed = value.trim();
            if (trimmed.isBlank()) {
                continue;
            }
            result.add(trimmed.toLowerCase(Locale.ROOT));
        }
        return result;
    }

    private boolean containsAny(String content, List<String> keywords) {
        if (content == null || content.isBlank()) {
            return false;
        }
        if (keywords == null || keywords.isEmpty()) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword == null || keyword.isBlank()) {
                continue;
            }
            if (content.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String buildContent(RssItem item) {
        if (item == null) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        addIfPresent(parts, item.getTitle());
        addIfPresent(parts, item.getSummary());
        addIfPresent(parts, item.getFeedTitle());
        addIfPresent(parts, item.getPublishedAt());
        return String.join(" ", parts).trim();
    }

    private void addIfPresent(List<String> parts, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        parts.add(value);
    }
}
