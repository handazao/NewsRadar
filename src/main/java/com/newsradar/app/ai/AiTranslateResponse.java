package com.newsradar.app.ai;

import java.util.List;

public record AiTranslateResponse(String title, List<String> facts) {
}
