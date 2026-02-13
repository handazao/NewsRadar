package com.newsradar.app.rss;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RssSourceRepository extends JpaRepository<RssSourceEntity, Long> {
}
