package com.newsradar.app.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ai")
public class AiProperties {
    /**
     * Google Gemini API key
     */
    private String apiKey;

    /**
     * Model name, default to a stable Gemini Flash model.
     */
    private String model = "models/gemini-2.5-flash";

    /**
     * Enable AI judge filtering.
     */
    private boolean judgeEnabled = true;

    /**
     * When Gemini fails, fall back to rule-based judge.
     */
    private boolean fallbackToRules = true;

    /**
     * Enable translation for title and summary facts.
     */
    private boolean translateEnabled = false;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public boolean isJudgeEnabled() {
        return judgeEnabled;
    }

    public void setJudgeEnabled(boolean judgeEnabled) {
        this.judgeEnabled = judgeEnabled;
    }

    public boolean isFallbackToRules() {
        return fallbackToRules;
    }

    public void setFallbackToRules(boolean fallbackToRules) {
        this.fallbackToRules = fallbackToRules;
    }

    public boolean isTranslateEnabled() {
        return translateEnabled;
    }

    public void setTranslateEnabled(boolean translateEnabled) {
        this.translateEnabled = translateEnabled;
    }

    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }
}
