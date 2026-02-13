package com.newsradar.app.ai;

public record AiSummaryRequest(String title, String source, String url, String content)
        implements AiBaseRequest {
}
