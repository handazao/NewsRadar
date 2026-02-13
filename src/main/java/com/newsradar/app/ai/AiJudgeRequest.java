package com.newsradar.app.ai;

public record AiJudgeRequest(String title, String source, String url, String content)
        implements AiBaseRequest {
}
