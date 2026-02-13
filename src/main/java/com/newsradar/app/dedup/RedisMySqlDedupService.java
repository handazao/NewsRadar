package com.newsradar.app.dedup;

import java.time.Instant;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RedisMySqlDedupService implements DedupService {
    private static final Logger log = LoggerFactory.getLogger(RedisMySqlDedupService.class);

    private final StringRedisTemplate redisTemplate;
    private final ProcessedUrlRepository repository;
    private final DedupProperties properties;

    public RedisMySqlDedupService(
            StringRedisTemplate redisTemplate,
            ProcessedUrlRepository repository,
            DedupProperties properties
    ) {
        this.redisTemplate = redisTemplate;
        this.repository = repository;
        this.properties = properties;
    }

    @Override
    public boolean isDuplicate(String value) {
        return !markIfNew(value);
    }

    @Override
    public boolean markIfNew(String value) {
        try {
            String normalized = UrlHashing.normalize(value);
            if (normalized == null) {
                return true;
            }
            String hash = UrlHashing.sha256(normalized);
            String redisKey = properties.getRedisKey();

            if (Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(redisKey, hash))) {
                return false;
            }

            if (repository.existsById(hash)) {
                redisTemplate.opsForSet().add(redisKey, hash);
                return false;
            }

            try {
                repository.save(new ProcessedUrl(hash, normalized, Instant.now()));
            } catch (DataIntegrityViolationException ex) {
                redisTemplate.opsForSet().add(redisKey, hash);
                return false;
            }

            redisTemplate.opsForSet().add(redisKey, hash);
            Duration ttl = properties.getRedisTtl();
            if (ttl != null && !ttl.isZero() && !ttl.isNegative()) {
                redisTemplate.expire(redisKey, ttl);
            }
            return true;
        } catch (Exception ex) {
            log.warn("Dedup failed; allowing item through. reason={}", ex.getClass().getSimpleName());
            return true;
        }
    }
}
