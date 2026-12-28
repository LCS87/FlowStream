package com.flowstream.processing.service;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Fast-path de idempotencia no Redis (SET NX EX). A garantia duravel
 * permanece no PostgreSQL (UNIQUE em processed_events); o Redis apenas
 * barata a checagem no caminho quente. Desligavel em ambientes sem Redis.
 */
@Service
public class IdempotencyService {

    private final StringRedisTemplate redisTemplate;
    private final boolean redisEnabled;
    private final long ttlSeconds;

    public IdempotencyService(
            StringRedisTemplate redisTemplate,
            @Value("${flowstream.idempotency.redis-enabled:true}") boolean redisEnabled,
            @Value("${flowstream.idempotency.ttl-seconds:86400}") long ttlSeconds) {
        this.redisTemplate = redisTemplate;
        this.redisEnabled = redisEnabled;
        this.ttlSeconds = ttlSeconds;
    }

    /** @return false quando a chave ja existe (mensagem repetida). */
    public boolean tryAcquire(String organizationId, String idempotencyKey) {
        if (!redisEnabled) {
            return true;
        }
        Boolean stored = redisTemplate.opsForValue().setIfAbsent(
                "idemp:%s:%s".formatted(organizationId, idempotencyKey),
                "1",
                Duration.ofSeconds(ttlSeconds));
        return Boolean.TRUE.equals(stored);
    }
}
