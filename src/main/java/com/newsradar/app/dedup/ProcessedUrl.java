package com.newsradar.app.dedup;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "processed_url")
public class ProcessedUrl {
    @Id
    @Column(length = 64, nullable = false)
    private String hash;

    @Column(length = 2048)
    private String url;

    @Column(nullable = false)
    private Instant createdAt;

    protected ProcessedUrl() {
    }

    public ProcessedUrl(String hash, String url, Instant createdAt) {
        this.hash = hash;
        this.url = url;
        this.createdAt = createdAt;
    }

    public String getHash() {
        return hash;
    }

    public String getUrl() {
        return url;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
