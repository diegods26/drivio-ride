package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.port.out.DriverLocationRateLimiter;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

@Component
public class RedisDriverLocationRateLimiter implements DriverLocationRateLimiter {

    private static final String KEY_PREFIX = "drivio:location:rate:";

    private final StringRedisTemplate redisTemplate;

    public RedisDriverLocationRateLimiter(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryAcquire(UUID driverId, Duration minimumInterval) {
        Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                KEY_PREFIX + driverId,
                "1",
                minimumInterval
        );
        return Boolean.TRUE.equals(acquired);
    }
}
