package com.newsradar.app.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "alert")
public class AlertProperties {
    private boolean enabled = true;
    private boolean telegramEnabled = true;
    private boolean rssErrorsEnabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isTelegramEnabled() {
        return telegramEnabled;
    }

    public void setTelegramEnabled(boolean telegramEnabled) {
        this.telegramEnabled = telegramEnabled;
    }

    public boolean isRssErrorsEnabled() {
        return rssErrorsEnabled;
    }

    public void setRssErrorsEnabled(boolean rssErrorsEnabled) {
        this.rssErrorsEnabled = rssErrorsEnabled;
    }
}
