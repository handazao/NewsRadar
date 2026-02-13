package com.newsradar.app.ai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

@Component
public class AiPromptTemplates {
    private final String judgeTemplate;
    private final String summaryTemplate;
    private final String translateTemplate;

    public AiPromptTemplates() {
        this.judgeTemplate = loadTemplate("ai/prompts/judge.txt");
        this.summaryTemplate = loadTemplate("ai/prompts/summary.txt");
        this.translateTemplate = loadTemplate("ai/prompts/translate.txt");
    }

    public String judgeTemplate() {
        return judgeTemplate;
    }

    public String summaryTemplate() {
        return summaryTemplate;
    }

    public String translateTemplate() {
        return translateTemplate;
    }

    public String renderJudge(AiJudgeRequest request) {
        return render(judgeTemplate, request);
    }

    public String renderSummary(AiSummaryRequest request) {
        return render(summaryTemplate, request);
    }

    public String renderTranslate(String title, List<String> facts) {
        return translateTemplate
                .replace("{{title}}", valueOrEmpty(title))
                .replace("{{facts}}", renderFacts(facts));
    }

    private String render(String template, AiBaseRequest request) {
        return template
                .replace("{{title}}", valueOrEmpty(request.title()))
                .replace("{{source}}", valueOrEmpty(request.source()))
                .replace("{{url}}", valueOrEmpty(request.url()))
                .replace("{{content}}", valueOrEmpty(request.content()));
    }

    private String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private String renderFacts(List<String> facts) {
        if (facts == null || facts.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (String fact : facts) {
            if (fact == null || fact.isBlank()) {
                continue;
            }
            builder.append("- ").append(fact.trim()).append("\n");
        }
        return builder.toString().trim();
    }

    private String loadTemplate(String path) {
        try {
            ClassPathResource resource = new ClassPathResource(path);
            return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load prompt template: " + path, ex);
        }
    }
}
