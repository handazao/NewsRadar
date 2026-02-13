package com.newsradar.app.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AiService {
    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private static final int MIN_CONTENT_LENGTH = 80;
    private static final Pattern DATE_PATTERN =
            Pattern.compile("(\\d{4}年|\\d{1,2}月\\d{1,2}日|\\d{4}-\\d{1,2}-\\d{1,2})");

    private static final List<String> AD_KEYWORDS =
            List.of("广告", "促销", "优惠", "折扣", "招商", "加盟", "招聘", "报名", "购票", "订阅", "推广", "营销");

    private static final List<String> RUMOR_KEYWORDS =
            List.of("传闻", "谣言", "未经证实", "猜测", "网传", "疑似", "或将", "可能");

    private static final List<String> EVENT_KEYWORDS =
            List.of(
                    "宣布",
                    "发布",
                    "发生",
                    "通报",
                    "报道",
                    "称",
                    "表示",
                    "确认",
                    "起诉",
                    "判决",
                    "融资",
                    "收购",
                    "裁员",
                    "事故",
                    "爆炸",
                    "地震",
                    "洪水",
                    "停电",
                    "停运",
                    "下调",
                    "上调",
                    "批准",
                    "签署",
                    "达成",
                    "警报",
                    "封锁",
                    "禁令",
                    "制裁",
                    "降息",
                    "加息");

    private static final List<String> ORG_KEYWORDS =
            List.of("公司", "政府", "警方", "法院", "委员会", "大学", "研究所", "机构", "部", "局", "署", "集团", "银行", "交易所");

    private static final List<String> IMPACT_KEYWORDS =
            List.of("影响", "导致", "波及", "损失", "上涨", "下跌", "风险", "停运", "停产", "扩散", "刺激", "推动", "压制", "拖累", "改善", "提升");

    private static final List<String> STANCE_POSITIVE = List.of("支持", "肯定", "赞同", "欢迎", "积极", "利好");
    private static final List<String> STANCE_NEGATIVE = List.of("反对", "质疑", "批评", "担忧", "不满", "抗议", "抵制", "负面", "争议");

    private final AiPromptTemplates promptTemplates;
    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;
    private final AiProperties properties;

    public AiService(
            AiPromptTemplates promptTemplates,
            GeminiClient geminiClient,
            ObjectMapper objectMapper,
            AiProperties properties) {
        this.promptTemplates = promptTemplates;
        this.geminiClient = geminiClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public AiJudgeResponse judge(AiJudgeRequest request) {
        if (!properties.isJudgeEnabled()) {
            return new AiJudgeResponse("YES", "AI judge disabled");
        }

        AiJudgeResponse fallback = properties.isFallbackToRules()
                ? ruleJudge(request)
                : new AiJudgeResponse("YES", "AI fallback disabled");

        if (!geminiClient.isEnabled()) {
            return fallback;
        }

        try {
            String prompt = promptTemplates.renderJudge(request);
            String llmText = geminiClient.generateText(prompt);
            AiJudgeResponse parsed = parseJudgeResponse(llmText, fallback);
            if (parsed != null) {
                return parsed;
            }
        } catch (Exception ex) {
            if (properties.isFallbackToRules()) {
                log.warn("Gemini judge fallback to rules: {}", ex.getMessage());
            } else {
                log.warn("Gemini judge failed; allowing item through: {}", ex.getMessage());
            }
        }

        return fallback;
    }

    public AiSummaryResponse summarize(AiSummaryRequest request) {
        AiSummaryResponse fallback = ruleSummary(request);

        if (!geminiClient.isEnabled()) {
            return fallback;
        }

        try {
            String prompt = promptTemplates.renderSummary(request);
            String llmText = geminiClient.generateText(prompt);
            AiSummaryResponse parsed = parseSummaryResponse(llmText, fallback);
            if (parsed != null) {
                return parsed;
            }
        } catch (Exception ex) {
            log.warn("Gemini summary fallback to rules: {}", ex.getMessage());
        }

        return fallback;
    }

    public AiTranslateResponse translateTitleAndFacts(String title, List<String> facts) {
        List<String> safeFacts = facts == null ? List.of() : facts;
        if (!properties.isTranslateEnabled()) {
            return new AiTranslateResponse(title, safeFacts);
        }
        if (!geminiClient.isEnabled()) {
            return new AiTranslateResponse(title, safeFacts);
        }
        if (!needsTranslation(title, safeFacts)) {
            return new AiTranslateResponse(title, safeFacts);
        }
        try {
            String prompt = promptTemplates.renderTranslate(title, safeFacts);
            String llmText = geminiClient.generateText(prompt);
            AiTranslateResponse parsed = parseTranslateResponse(llmText, title, safeFacts);
            if (parsed != null) {
                return parsed;
            }
        } catch (Exception ex) {
            log.warn("Gemini translate failed; keeping original: {}", ex.getMessage());
        }
        return new AiTranslateResponse(title, safeFacts);
    }

    public String judgePrompt(AiJudgeRequest request) {
        return promptTemplates.renderJudge(request);
    }

    public String summaryPrompt(AiSummaryRequest request) {
        return promptTemplates.renderSummary(request);
    }

    public String translatePrompt(String title, List<String> facts) {
        return promptTemplates.renderTranslate(title, facts == null ? List.of() : facts);
    }

    // -------- Gemini parsing + fallbacks --------
    private AiJudgeResponse parseJudgeResponse(String text, AiJudgeResponse fallback) {
        String json = extractJson(text);
        if (json == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            String decision = node.path("decision").asText(null);
            String reason = node.path("reason").asText(null);
            if (decision == null) {
                return null;
            }
            decision = decision.trim().toUpperCase(Locale.ROOT);
            if (!decision.equals("YES") && !decision.equals("NO")) {
                return null;
            }
            if (reason == null || reason.isBlank()) {
                reason = fallback.reason();
            }
            return new AiJudgeResponse(decision, reason.trim());
        } catch (Exception ex) {
            log.debug("Failed to parse judge JSON: {}", ex.getMessage());
            return null;
        }
    }

    private AiSummaryResponse parseSummaryResponse(String text, AiSummaryResponse fallback) {
        String json = extractJson(text);
        if (json == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            List<String> facts = toList(node.path("facts"));
            List<String> impact = toList(node.path("impact"));
            List<String> stance = toList(node.path("stance"));

            if (facts.isEmpty()) {
                facts = fallback.facts();
            }
            if (impact.isEmpty()) {
                impact = fallback.impact();
            }
            if (stance.isEmpty()) {
                stance = fallback.stance();
            }
            return new AiSummaryResponse(facts, impact, stance);
        } catch (Exception ex) {
            log.debug("Failed to parse summary JSON: {}", ex.getMessage());
            return null;
        }
    }

    private AiTranslateResponse parseTranslateResponse(String text, String fallbackTitle, List<String> fallbackFacts) {
        String json = extractJson(text);
        if (json == null) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            String title = node.path("title").asText(null);
            List<String> facts = toList(node.path("facts"));
            if (title == null || title.isBlank()) {
                title = fallbackTitle;
            } else {
                title = title.trim();
            }
            if (facts.isEmpty()) {
                facts = fallbackFacts;
            }
            return new AiTranslateResponse(title, facts);
        } catch (Exception ex) {
            log.debug("Failed to parse translate JSON: {}", ex.getMessage());
            return null;
        }
    }

    private List<String> toList(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(item -> {
                String text = item.asText("").trim();
                if (!text.isBlank()) {
                    list.add(text);
                }
            });
        }
        return list;
    }

    private String extractJson(String text) {
        if (text == null) {
            return null;
        }
        String cleaned = text.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("```(json)?", "");
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3);
            }
        }
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return cleaned.substring(start, end + 1);
        }
        return null;
    }

    private boolean needsTranslation(String title, List<String> facts) {
        if ((title == null || title.isBlank()) && (facts == null || facts.isEmpty())) {
            return false;
        }
        if (containsCjk(title)) {
            boolean allFactsChinese = true;
            if (facts != null) {
                for (String fact : facts) {
                    if (fact != null && !fact.isBlank() && !containsCjk(fact)) {
                        allFactsChinese = false;
                        break;
                    }
                }
            }
            return !allFactsChinese;
        }
        return true;
    }

    private boolean containsCjk(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch >= '\u4E00' && ch <= '\u9FFF') {
                return true;
            }
        }
        return false;
    }

    // -------- Rule-based fallback logic (original) --------
    private AiJudgeResponse ruleJudge(AiJudgeRequest request) {
        String content = normalize(request.content());
        String context = normalizeContext(request);

        if (content.isBlank()) {
            return new AiJudgeResponse("NO", "内容为空");
        }

        if (content.length() < MIN_CONTENT_LENGTH) {
            return new AiJudgeResponse("NO", "内容过短，信息不足");
        }

        if (containsAny(context, AD_KEYWORDS)) {
            return new AiJudgeResponse("NO", "偏广告或营销信息");
        }

        if (containsAny(context, RUMOR_KEYWORDS)) {
            return new AiJudgeResponse("NO", "疑似传闻，缺少证据");
        }

        boolean hasEvent = containsAny(context, EVENT_KEYWORDS);
        boolean hasOrg = containsAny(context, ORG_KEYWORDS);
        boolean hasTime = DATE_PATTERN.matcher(context).find() || containsRelativeTime(context);

        if (countTrue(hasEvent, hasOrg, hasTime) >= 2) {
            return new AiJudgeResponse("YES", "信息要素较完整，可核验");
        }

        return new AiJudgeResponse("NO", "缺少明确事件或主体");
    }

    private AiSummaryResponse ruleSummary(AiSummaryRequest request) {
        String content = normalize(request.content());
        List<String> sentences = splitSentences(content);

        List<String> facts = new ArrayList<>();
        for (String sentence : sentences) {
            if (facts.size() >= 3) {
                break;
            }
            String trimmed = trimToMax(sentence, 60);
            if (!trimmed.isBlank()) {
                facts.add(trimmed);
            }
        }

        if (facts.isEmpty() && !content.isBlank()) {
            facts.add(trimToMax(content, 60));
        }

        List<String> impact = new ArrayList<>();
        for (String sentence : sentences) {
            if (impact.size() >= 2) {
                break;
            }
            if (containsAny(sentence, IMPACT_KEYWORDS)) {
                impact.add(trimToMax(sentence, 60));
            }
        }
        if (impact.isEmpty()) {
            impact.add("可能影响相关行业或受众");
        }

        List<String> stance = new ArrayList<>();
        String stanceValue = "中性";
        if (containsAny(content, STANCE_NEGATIVE)) {
            stanceValue = "存在反对或争议观点";
        } else if (containsAny(content, STANCE_POSITIVE)) {
            stanceValue = "整体倾向正面或支持";
        }
        stance.add(stanceValue);

        return new AiSummaryResponse(facts, impact, stance);
    }

    private String normalizeContext(AiBaseRequest request) {
        return normalize(String.join(" ",
                valueOrEmpty(request.title()),
                valueOrEmpty(request.source()),
                valueOrEmpty(request.content())));
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private boolean containsAny(String content, List<String> keywords) {
        if (content == null || content.isBlank()) {
            return false;
        }
        for (String keyword : keywords) {
            if (content.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsRelativeTime(String content) {
        String normalized = content.toLowerCase(Locale.ROOT);
        return normalized.contains("今日")
                || normalized.contains("今天")
                || normalized.contains("昨日")
                || normalized.contains("昨天")
                || normalized.contains("本周")
                || normalized.contains("本月")
                || normalized.contains("今年")
                || normalized.contains("上周")
                || normalized.contains("周一")
                || normalized.contains("周二")
                || normalized.contains("周三")
                || normalized.contains("周四")
                || normalized.contains("周五")
                || normalized.contains("周六")
                || normalized.contains("周日");
    }

    private int countTrue(boolean... values) {
        int count = 0;
        for (boolean value : values) {
            if (value) {
                count += 1;
            }
        }
        return count;
    }

    private List<String> splitSentences(String content) {
        if (content == null || content.isBlank()) {
            return List.of();
        }
        String[] parts = content.split("[。！？!?\\n\\r\\.]");
        List<String> sentences = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isBlank()) {
                sentences.add(trimmed);
            }
        }
        return sentences;
    }

    private String trimToMax(String text, int max) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.length() <= max) {
            return trimmed;
        }
        return trimmed.substring(0, max) + "…";
    }
}
