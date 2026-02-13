package com.newsradar.app.logging;

import com.newsradar.app.rss.RssItem;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class RunLogService {
    private static final Logger log = LoggerFactory.getLogger(RunLogService.class);
    private static final int MAX_TITLE = 512;
    private static final int MAX_LINK = 2048;
    private static final int MAX_SOURCE = 255;
    private static final int MAX_STATUS = 32;
    private static final int MAX_ERROR = 2048;
    private static final int SAFE_MAX = 250;

    private final RunLogRepository runLogRepository;
    private final PushLogRepository pushLogRepository;

    public RunLogService(RunLogRepository runLogRepository, PushLogRepository pushLogRepository) {
        this.runLogRepository = runLogRepository;
        this.pushLogRepository = pushLogRepository;
    }

    public RunLog startRun(int sourceCount) {
        RunLog runLog = new RunLog();
        runLog.setStartedAt(Instant.now());
        runLog.setSourceCount(sourceCount);
        runLog.setStatus("RUNNING");
        return runLogRepository.save(runLog);
    }

    public void completeRun(RunLog runLog, RunLogSummary summary) {
        runLog.setFinishedAt(Instant.now());
        runLog.setTotalItems(summary.totalItems());
        runLog.setFilteredCount(summary.filteredCount());
        runLog.setSentCount(summary.sentCount());
        runLog.setFailedCount(summary.failedCount());
        runLog.setRssErrorCount(summary.rssErrorCount());
        runLog.setAiErrorCount(summary.aiErrorCount());
        runLog.setStatus(summary.failedCount() > 0 || summary.rssErrorCount() > 0 || summary.aiErrorCount() > 0
                ? "WARN"
                : "SUCCESS");
        runLogRepository.save(runLog);
    }

    public void recordPush(RunLog runLog, RssItem item, boolean success, String errorMessage) {
        PushLog pushLog = buildPushLog(runLog, item, success, errorMessage,
                MAX_TITLE, MAX_LINK, MAX_SOURCE, MAX_STATUS, MAX_ERROR);
        try {
            pushLogRepository.save(pushLog);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Push log save failed; retrying with safe lengths. reason={}", ex.getMessage());
            PushLog fallback = buildPushLog(runLog, item, success, errorMessage,
                    SAFE_MAX, SAFE_MAX, SAFE_MAX, MAX_STATUS, SAFE_MAX);
            try {
                pushLogRepository.save(fallback);
            } catch (Exception retryEx) {
                log.warn("Push log save failed after truncation: {}", retryEx.getMessage());
            }
        }
    }

    private PushLog buildPushLog(
            RunLog runLog,
            RssItem item,
            boolean success,
            String errorMessage,
            int maxTitle,
            int maxLink,
            int maxSource,
            int maxStatus,
            int maxError) {
        PushLog pushLog = new PushLog();
        pushLog.setRunLog(runLog);
        pushLog.setCreatedAt(Instant.now());
        if (item != null) {
            pushLog.setTitle(trimToLength(item.getTitle(), maxTitle));
            pushLog.setLink(trimToLength(item.getLink(), maxLink));
            pushLog.setSource(trimToLength(firstNonBlank(item.getFeedTitle(), item.getSource()), maxSource));
        }
        pushLog.setStatus(trimToLength(success ? "SENT" : "FAILED", maxStatus));
        pushLog.setErrorMessage(trimToLength(errorMessage, maxError));
        return pushLog;
    }

    private String trimToLength(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            return null;
        }
        if (maxLength > 0 && trimmed.length() > maxLength) {
            return trimmed.substring(0, maxLength);
        }
        return trimmed;
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }
}
