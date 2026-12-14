package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.dto.DriverLocationUpdate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RedisDriverLocationIntegrationTest {

        private UUID testDriverId;

    @Autowired
    private RedisDriverLocationStore locationStore;

    @Autowired
    private RedisDriverLocationRateLimiter rateLimiter;

    @Autowired
    private StringRedisTemplate redisTemplate;

        @AfterEach
        void cleanUpOnlyTestKeys() {
                if (testDriverId != null) {
                        String member = testDriverId.toString();
                        redisTemplate.opsForZSet().remove(RedisDriverLocationStore.LEASE_INDEX_KEY, member);
                        redisTemplate.opsForGeo().remove(RedisDriverLocationStore.GEO_INDEX_KEY, member);
                        redisTemplate.delete(RedisDriverLocationStore.snapshotKey(member));
                        redisTemplate.delete("drivio:location:rate:" + member);
                }
        }

    @Test
    void shouldStoreLocationWithExpiringSnapshotAndRemoveExpiredGeoMember() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;
        DriverLocationUpdate update = new DriverLocationUpdate(
                driverId,
                -23.5505,
                -46.6333,
                8.0,
                45.0,
                Instant.now()
        );

        locationStore.save(update);

        String snapshotKey = RedisDriverLocationStore.snapshotKey(driverId.toString());
        assertThat(redisTemplate.getExpire(snapshotKey))
                .isBetween(1L, RedisDriverLocationStore.LOCATION_TTL.toSeconds());
        assertThat(redisTemplate.opsForHash().get(snapshotKey, "latitude"))
                .isEqualTo("-23.5505");
        assertThat(redisTemplate.opsForGeo()
                .position(RedisDriverLocationStore.GEO_INDEX_KEY, driverId.toString()))
                .singleElement()
                .satisfies(point -> {
                    assertThat(point.getX()).isCloseTo(-46.6333, org.assertj.core.data.Offset.offset(0.00001));
                    assertThat(point.getY()).isCloseTo(-23.5505, org.assertj.core.data.Offset.offset(0.00001));
                });

        redisTemplate.opsForZSet().add(
                RedisDriverLocationStore.LEASE_INDEX_KEY,
                driverId.toString(),
                Instant.now().minusSeconds(1).getEpochSecond()
        );
        locationStore.removeExpired(Instant.now());

        assertThat(redisTemplate.hasKey(snapshotKey)).isFalse();
        assertThat(redisTemplate.opsForGeo()
                .position(RedisDriverLocationStore.GEO_INDEX_KEY, driverId.toString()))
                .singleElement()
                .isNull();
    }

    @Test
    void rateLimiterShouldAllowOnlyOneUpdateWithinInterval() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        assertThat(rateLimiter.tryAcquire(driverId, Duration.ofSeconds(1))).isTrue();
        assertThat(rateLimiter.tryAcquire(driverId, Duration.ofSeconds(1))).isFalse();
    }
}
