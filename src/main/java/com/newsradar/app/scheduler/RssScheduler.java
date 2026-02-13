package com.newsradar.app.scheduler;

import com.newsradar.app.ai.AiJudgeRequest;
import com.newsradar.app.ai.AiJudgeResponse;
import com.newsradar.app.ai.AiService;
import com.newsradar.app.ai.AiSummaryRequest;
import com.newsradar.app.ai.AiSummaryResponse;
import com.newsradar.app.ai.AiTranslateResponse;
import com.newsradar.app.alert.AiFailure;
import com.newsradar.app.alert.AlertService;
import com.newsradar.app.logging.RunLog;
import com.newsradar.app.logging.RunLogService;
import com.newsradar.app.logging.RunLogSummary;
import com.newsradar.app.rss.RssError;
import com.newsradar.app.rss.RssFetchResponse;
import com.newsradar.app.rss.RssItem;
import com.newsradar.app.rss.RssItemFilter;
import com.newsradar.app.rss.RssService;
import com.newsradar.app.rss.RssSourceRegistry;
import com.newsradar.app.telegram.TelegramMessageSender;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RssScheduler {
    private static final Logger log = LoggerFactory.getLogger(RssScheduler.class);
    private static final int SAMPLE_LIMIT = 5;

    private final RssService rssService;
    private final AiService aiService;
    private final TelegramMessageSender telegramMessageSender;
    private final RssSchedulerProperties properties;
    private final RssItemFilter itemFilter;
    private final RunLogService runLogService;
    private final AlertService alertService;
    private final RssSourceRegistry sourceRegistry;

    public RssScheduler(
            RssService rssService,
            AiService aiService,
            TelegramMessageSender telegramMessageSender,
            RssSchedulerProperties properties,
            RssItemFilter itemFilter,
            RunLogService runLogService,
            AlertService alertService,
            RssSourceRegistry sourceRegistry) {
        this.rssService = rssService;
        this.aiService = aiService;
        this.telegramMessageSender = telegramMessageSender;
        this.properties = properties;
        this.itemFilter = itemFilter;
        this.runLogService = runLogService;
        this.alertService = alertService;
        this.sourceRegistry = sourceRegistry;
    }

    @Scheduled(
            fixedDelayString = "#{@rssSchedulerProperties.delayMs}",
            initialDelayString = "#{@rssSchedulerProperties.initialDelayMs}")
    public void pollRssAndDispatch() {
        log.info("RSS scheduler tick: fetching sources.");
        RunLog runLog = runLogService.startRun(sourceRegistry.listEnabledUrls().size());

        RssFetchResponse response = rssService.fetchAll();
        List<RssError> errors = response.getErrors();
        logErrors(errors);
        if (errors != null && !errors.isEmpty()) {
            alertService.notifyRssErrors(errors);
        }

        List<RssItem> items = response.getItems();
        if (items == null || items.isEmpty()) {
            log.info("RSS scheduler: no new items.");
            RunLogSummary summary = new RunLogSummary(0, 0, 0, 0, errorCount(errors), 0);
            runLogService.completeRun(runLog, summary);
            return;
        }

        log.info("RSS scheduler received {} items (deduped). Samples: {}", items.size(), sampleTitles(items));

        int sent = 0;
        int filtered = 0;
        int failed = 0;
        List<AiFailure> aiFailures = new ArrayList<>();

        for (RssItem item : items) {
            try {
                if (!itemFilter.passesKeywordFilter(item)) {
                    filtered += 1;
                    log.info("Filtered by keyword: title='{}' source='{}'", safeTitle(item), item.getSource());
                    continue;
                }
                String judgeReason = shouldSend(item, aiFailures);
                if (judgeReason != null) {
                    filtered += 1;
                    log.info("Filtered by AI judge: title='{}' source='{}' reason={}", safeTitle(item), item.getSource(), judgeReason);
                    continue;
                }
                AiSummaryResponse summary = summarize(item, aiFailures);
                AiTranslateResponse translation = aiService.translateTitleAndFacts(
                        item.getTitle(),
                        summary == null ? List.of() : summary.facts());
                String message = formatMessage(item, summary, translation);
                boolean pushed = telegramMessageSender.sendToDefaultChat(message);
                runLogService.recordPush(runLog, item, pushed, pushed ? null : "Telegram send failed");
                if (pushed) {
                    sent += 1;
                } else {
                    failed += 1;
                }
            } catch (Exception ex) {
                failed += 1;
                log.warn("RSS scheduler failed to process item {}", safeTitle(item), ex);
                runLogService.recordPush(runLog, item, false, ex.getMessage());
            }
        }

        if (!aiFailures.isEmpty()) {
            alertService.notifyAiFailures(aiFailures);
        }
        RunLogSummary summary = new RunLogSummary(
                items.size(),
                filtered,
                sent,
                failed,
                errorCount(errors),
                aiFailures.size());
        runLogService.completeRun(runLog, summary);

        log.info("RSS scheduler done: sent={}, filtered={}, failed={}, total={}",
                sent, filtered, failed, items.size());
    }

    private void logErrors(List<RssError> errors) {
        if (errors == null || errors.isEmpty()) {
            return;
        }
        for (RssError error : errors) {
            if (error == null) {
                continue;
            }
            log.warn("RSS fetch error from {}: {}", error.getSource(), error.getMessage());
        }
    }

    /**
     * @return null if allowed to send; otherwise the rejection reason.
     */
    private String shouldSend(RssItem item, List<AiFailure> aiFailures) {
        AiJudgeRequest request = new AiJudgeRequest(
                valueOrEmpty(item.getTitle()),
                valueOrEmpty(item.getFeedTitle()),
                valueOrEmpty(item.getLink()),
                buildContent(item));
        AiJudgeResponse response;
        try {
            response = aiService.judge(request);
        } catch (Exception ex) {
            aiFailures.add(new AiFailure(safeTitle(item), item == null ? null : item.getLink(), "judge", ex.getMessage()));
            throw ex;
        }
        if (response == null) {
            return "AI judge returned null";
        }
        boolean allow = "YES".equalsIgnoreCase(response.decision());
        return allow ? null : response.reason();
    }

    private AiSummaryRequest toSummaryRequest(RssItem item) {
        return new AiSummaryRequest(
                valueOrEmpty(item.getTitle()),
                valueOrEmpty(item.getFeedTitle()),
                valueOrEmpty(item.getLink()),
                buildContent(item));
    }

    private AiSummaryResponse summarize(RssItem item, List<AiFailure> aiFailures) {
        try {
            return aiService.summarize(toSummaryRequest(item));
        } catch (Exception ex) {
            aiFailures.add(new AiFailure(safeTitle(item), item == null ? null : item.getLink(), "summary", ex.getMessage()));
            throw ex;
        }
    }

    private String buildContent(RssItem item) {
        List<String> parts = new ArrayList<>();
        if (item.getTitle() != null && !item.getTitle().isBlank()) {
            parts.add(item.getTitle());
        }
        if (item.getSummary() != null && !item.getSummary().isBlank()) {
            parts.add(item.getSummary());
        }
        if (item.getPublishedAt() != null && !item.getPublishedAt().isBlank()) {
            parts.add(item.getPublishedAt());
        }
        return String.join(" ", parts).trim();
    }

    private String formatMessage(RssItem item, AiSummaryResponse summary, AiTranslateResponse translation) {
        StringBuilder builder = new StringBuilder();
        builder.append("NewsRadar 报警").append("\n");
        String title = translation == null || translation.title() == null || translation.title().isBlank()
                ? item.getTitle()
                : translation.title();
        appendLine(builder, "标题", title);
        appendLine(builder, "来源", firstNonBlank(item.getFeedTitle(), item.getSource()));
        appendLine(builder, "时间", item.getPublishedAt());
        appendLine(builder, "链接", item.getLink());

        if (summary != null) {
            List<String> factsList = summary.facts();
            if (translation != null && translation.facts() != null && !translation.facts().isEmpty()) {
                factsList = translation.facts();
            }
            String facts = joinList(factsList);
            String impact = joinList(summary.impact());
            String stance = joinList(summary.stance());
            appendLine(builder, "要点", facts);
            appendLine(builder, "影响", impact);
            appendLine(builder, "立场", stance);
        }

        return builder.toString().trim();
    }

    private void appendLine(StringBuilder builder, String label, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        builder.append(label).append(": ").append(value.trim()).append("\n");
    }

    private String joinList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return String.join("；", values);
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

    private String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private String safeTitle(RssItem item) {
        if (item == null) {
            return "(null item)";
        }
        String title = item.getTitle();
        return title == null || title.isBlank() ? "(untitled)" : title;
    }

    private List<String> sampleTitles(List<RssItem> items) {
        List<String> samples = new ArrayList<>();
        if (items == null) {
            return samples;
        }
        for (RssItem item : items) {
            if (samples.size() >= SAMPLE_LIMIT) {
                break;
            }
            samples.add(safeTitle(item));
        }
        return samples;
    }

    private int errorCount(List<RssError> errors) {
        return errors == null ? 0 : errors.size();
    }
}
