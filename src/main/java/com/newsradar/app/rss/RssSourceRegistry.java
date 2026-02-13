package com.newsradar.app.rss;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RssSourceRegistry {
    private static final Logger log = LoggerFactory.getLogger(RssSourceRegistry.class);
    private static final TypeReference<List<RssSourceDefinition>> SOURCE_LIST =
            new TypeReference<>() {
            };

    private final RssProperties properties;
    private final ObjectMapper objectMapper;
    private final RssSourceRepository repository;

    public RssSourceRegistry(
            RssProperties properties,
            ObjectMapper objectMapper,
            RssSourceRepository repository) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.repository = repository;
    }

    public List<RssSourceEntry> listAllSources() {
        Map<String, RssSourceEntry> merged = new LinkedHashMap<>();
        addEntries(merged, "config", toEntries(properties.getSources()));
        addEntries(merged, "file", loadFromFiles(properties.getSourceFiles()));
        addEntries(merged, "db", toEntries(repository.findAll()));
        return new ArrayList<>(merged.values());
    }

    public List<String> listEnabledUrls() {
        List<String> urls = new ArrayList<>();
        for (RssSourceEntry entry : listAllSources()) {
            if (entry == null || !entry.enabled()) {
                continue;
            }
            String url = entry.url();
            if (url == null || url.isBlank()) {
                continue;
            }
            urls.add(url.trim());
        }
        return urls;
    }

    private void addEntries(Map<String, RssSourceEntry> merged, String origin, List<RssSourceEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        for (RssSourceEntry entry : entries) {
            if (entry == null) {
                continue;
            }
            String url = entry.url();
            if (url == null || url.isBlank()) {
                continue;
            }
            String key = url.trim();
            if (!merged.containsKey(key)) {
                merged.put(key, new RssSourceEntry(entry.id(), entry.name(), key, entry.enabled(), origin));
            }
        }
    }

    private List<RssSourceEntry> loadFromFiles(List<String> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<RssSourceEntry> results = new ArrayList<>();
        for (String file : files) {
            if (file == null || file.isBlank()) {
                continue;
            }
            Path path = Path.of(file.trim());
            if (!Files.exists(path)) {
                log.warn("RSS source file not found: {}", path);
                continue;
            }
            try {
                List<RssSourceDefinition> sources = objectMapper.readValue(path.toFile(), SOURCE_LIST);
                results.addAll(toEntries(sources));
            } catch (IOException ex) {
                log.warn("Failed to load RSS sources from file {}: {}", path, ex.getMessage());
            }
        }
        return results;
    }

    private List<RssSourceEntry> toEntries(List<RssSourceDefinition> sources) {
        if (sources == null || sources.isEmpty()) {
            return List.of();
        }
        List<RssSourceEntry> entries = new ArrayList<>();
        for (RssSourceDefinition source : sources) {
            if (source == null) {
                continue;
            }
            entries.add(new RssSourceEntry(null, source.getName(), source.getUrl(), source.isEnabled(), null));
        }
        return entries;
    }

    private List<RssSourceEntry> toEntries(Iterable<RssSourceEntity> sources) {
        if (sources == null) {
            return List.of();
        }
        List<RssSourceEntry> entries = new ArrayList<>();
        for (RssSourceEntity source : sources) {
            if (source == null) {
                continue;
            }
            entries.add(new RssSourceEntry(source.getId(), source.getName(), source.getUrl(), source.isEnabled(), null));
        }
        return entries;
    }
}
