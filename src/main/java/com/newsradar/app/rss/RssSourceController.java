package com.newsradar.app.rss;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rss/sources")
public class RssSourceController {
    private final RssSourceRegistry registry;
    private final RssSourceRepository repository;

    public RssSourceController(RssSourceRegistry registry, RssSourceRepository repository) {
        this.registry = registry;
        this.repository = repository;
    }

    @GetMapping
    public List<RssSourceEntry> listAll() {
        return registry.listAllSources();
    }

    @GetMapping("/db")
    public List<RssSourceEntry> listDb() {
        return repository.findAll().stream()
                .map(source -> new RssSourceEntry(
                        source.getId(),
                        source.getName(),
                        source.getUrl(),
                        source.isEnabled(),
                        "db"))
                .toList();
    }

    @PostMapping("/db")
    @ResponseStatus(HttpStatus.CREATED)
    public RssSourceEntry create(@RequestBody RssSourceDefinition request) {
        RssSourceEntity entity = new RssSourceEntity();
        entity.setName(request.getName());
        entity.setUrl(request.getUrl());
        entity.setEnabled(request.isEnabled());
        RssSourceEntity saved = repository.save(entity);
        return new RssSourceEntry(saved.getId(), saved.getName(), saved.getUrl(), saved.isEnabled(), "db");
    }

    @PutMapping("/db/{id}")
    public RssSourceEntry update(@PathVariable("id") Long id, @RequestBody RssSourceDefinition request) {
        RssSourceEntity entity = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("RSS source not found: " + id));
        entity.setName(request.getName());
        entity.setUrl(request.getUrl());
        entity.setEnabled(request.isEnabled());
        RssSourceEntity saved = repository.save(entity);
        return new RssSourceEntry(saved.getId(), saved.getName(), saved.getUrl(), saved.isEnabled(), "db");
    }

    @DeleteMapping("/db/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        repository.deleteById(id);
    }
}
