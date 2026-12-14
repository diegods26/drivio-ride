package com.drivio.location.infrastructure.redis;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RedisDriverLocationStoreTest {

    @Test
    void shouldExpirePositionAtRecordedTimePlusFreshnessWindow() {
        Instant now = Instant.parse("2026-11-02T12:00:00Z");

        assertThat(RedisDriverLocationStore.remainingTtlSeconds(
                now,
                now.plusSeconds(5)
        )).isEqualTo(5);
    }

    @Test
    void shouldNotKeepAlreadyExpiredLocation() {
        Instant now = Instant.parse("2026-11-02T12:00:00Z");

        assertThat(RedisDriverLocationStore.remainingTtlSeconds(
                now,
                now.minusSeconds(1)
        )).isLessThan(1);
    }
}
