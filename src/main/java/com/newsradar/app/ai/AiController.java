package com.newsradar.app.ai;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/judge")
    public AiJudgeResponse judge(@RequestBody AiJudgeRequest request) {
        ensureContent(request.content());
        return aiService.judge(request);
    }

    @PostMapping("/summary")
    public AiSummaryResponse summary(@RequestBody AiSummaryRequest request) {
        ensureContent(request.content());
        return aiService.summarize(request);
    }

    private void ensureContent(String content) {
        if (content == null || content.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "content is required");
        }
    }
}
