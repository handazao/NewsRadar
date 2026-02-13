package com.newsradar.app.rss;

public record RssSourceEntry(
        Long id,
        String name,
        String url,
        boolean enabled,
        String origin) {
}
