package com.auction.config;

import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Configuration;
import jakarta.annotation.PreDestroy;

/**
 * Ensures the Redisson client shuts down gracefully when the Spring context closes,
 * releasing any held distributed locks before the JVM exits.
 */
@Configuration
public class RedissonShutdownConfig {

    private final RedissonClient redissonClient;

    public RedissonShutdownConfig(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @PreDestroy
    public void onShutdown() {
        if (!redissonClient.isShutdown() && !redissonClient.isShuttingDown()) {
            redissonClient.shutdown();
        }
    }
}
