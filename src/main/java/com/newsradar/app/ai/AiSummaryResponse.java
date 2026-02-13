package com.newsradar.app.ai;

import java.util.List;

public record AiSummaryResponse(List<String> facts, List<String> impact, List<String> stance) {
}
