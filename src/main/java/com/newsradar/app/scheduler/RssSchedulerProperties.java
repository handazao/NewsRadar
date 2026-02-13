package com.newsradar.app.scheduler;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "scheduler.rss")
public class RssSchedulerProperties {
    private int delayMinutes = 5;
    private int initialDelaySeconds = 10;

    public int getDelayMinutes() {
        return delayMinutes;
    }

    public void setDelayMinutes(int delayMinutes) {
        this.delayMinutes = delayMinutes;
    }

    public int getInitialDelaySeconds() {
        return initialDelaySeconds;
    }

    public void setInitialDelaySeconds(int initialDelaySeconds) {
        this.initialDelaySeconds = initialDelaySeconds;
    }

    public long getDelayMs() {
        return delayMinutes * 60_000L;
    }

    public long getInitialDelayMs() {
        return initialDelaySeconds * 1_000L;
    }
}
