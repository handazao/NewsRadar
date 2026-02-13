package com.newsradar.app.rss;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rss")
public class RssController {
    private final RssService rssService;

    public RssController(RssService rssService) {
        this.rssService = rssService;
    }

    @GetMapping("/fetch")
    public RssFetchResponse fetch(
            @RequestParam(value = "sources", required = false) String sourcesParam,
            @RequestParam(value = "dedup", required = false, defaultValue = "true") boolean dedup) {
        if (sourcesParam == null || sourcesParam.isBlank()) {
            return rssService.fetchAll(dedup);
        }

        List<String> sources = new ArrayList<>();
        Arrays.stream(sourcesParam.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .forEach(sources::add);

        return rssService.fetchFromSources(sources, dedup);
    }
}
