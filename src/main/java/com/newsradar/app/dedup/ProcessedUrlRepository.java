package com.newsradar.app.dedup;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedUrlRepository extends JpaRepository<ProcessedUrl, String> {
}
