package com.newsradar.app.logging;

public record RunLogSummary(
        int totalItems,
        int filteredCount,
        int sentCount,
        int failedCount,
        int rssErrorCount,
        int aiErrorCount) {
}
