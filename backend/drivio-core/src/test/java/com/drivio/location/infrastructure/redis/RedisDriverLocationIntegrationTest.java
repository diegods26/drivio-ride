
package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.dto.DriverLocationUpdate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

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

            redisTemplate.opsForZSet().remove(
                    RedisDriverLocationStore.LEASE_INDEX_KEY,
                    member
            );

            redisTemplate.opsForGeo().remove(
                    RedisDriverLocationStore.GEO_INDEX_KEY,
                    member
            );

            redisTemplate.delete(
                    RedisDriverLocationStore.snapshotKey(member)
            );

            redisTemplate.delete("drivio:location:rate:" + member);
        }
    }

    @Test
    void shouldStoreLocationWithExpiringSnapshotAndRemoveExpiredGeoMember() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        DriverLocationUpdate update = newUpdate(
                driverId,
                Instant.now(),
                -23.5505,
                -46.6333
        );

        assertThat(locationStore.save(update)).isTrue();

        String snapshotKey =
                RedisDriverLocationStore.snapshotKey(driverId.toString());

        assertThat(redisTemplate.getExpire(snapshotKey))
                .isBetween(
                        1L,
                        RedisDriverLocationStore.LOCATION_TTL.toSeconds()
                );

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "latitude"))
                .isEqualTo("-23.5505");

        assertThat(redisTemplate.opsForGeo()
                .position(
                        RedisDriverLocationStore.GEO_INDEX_KEY,
                        driverId.toString()
                ))
                .singleElement()
                .satisfies(point -> {
                    assertThat(point.getX()).isCloseTo(
                            -46.6333,
                            org.assertj.core.data.Offset.offset(0.00001)
                    );

                    assertThat(point.getY()).isCloseTo(
                            -23.5505,
                            org.assertj.core.data.Offset.offset(0.00001)
                    );
                });

        redisTemplate.opsForZSet().add(
                RedisDriverLocationStore.LEASE_INDEX_KEY,
                driverId.toString(),
                Instant.now().minusSeconds(1).getEpochSecond()
        );

        locationStore.removeExpired(Instant.now());

        assertThat(redisTemplate.hasKey(snapshotKey)).isFalse();

        assertThat(redisTemplate.opsForGeo()
                .position(
                        RedisDriverLocationStore.GEO_INDEX_KEY,
                        driverId.toString()
                ))
                .singleElement()
                .isNull();
    }

    @Test
    void shouldAcceptNewerLocationAndReplacePreviousPosition() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        Instant recordedAt = Instant.now().minusSeconds(3);

        DriverLocationUpdate firstUpdate = newUpdate(
                driverId,
                recordedAt,
                -23.5505,
                -46.6333
        );

        DriverLocationUpdate newerUpdate = newUpdate(
                driverId,
                recordedAt.plusMillis(100),
                -23.5510,
                -46.6340
        );

        assertThat(locationStore.save(firstUpdate)).isTrue();
        assertThat(locationStore.save(newerUpdate)).isTrue();

        String snapshotKey =
                RedisDriverLocationStore.snapshotKey(driverId.toString());

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "recordedAt"))
                .isEqualTo(newerUpdate.recordedAt().toString());

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "latitude"))
                .isEqualTo("-23.551");

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "longitude"))
                .isEqualTo("-46.634");
    }

    @Test
    void shouldRejectOlderLocationWithoutOverwritingNewerPosition() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        Instant recordedAt = Instant.now().minusSeconds(3);

        DriverLocationUpdate newerUpdate = newUpdate(
                driverId,
                recordedAt.plusMillis(200),
                -23.5510,
                -46.6340
        );

        DriverLocationUpdate olderUpdate = newUpdate(
                driverId,
                recordedAt,
                -23.5505,
                -46.6333
        );

        assertThat(locationStore.save(newerUpdate)).isTrue();
        assertThat(locationStore.save(olderUpdate)).isFalse();

        String snapshotKey =
                RedisDriverLocationStore.snapshotKey(driverId.toString());

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "recordedAt"))
                .isEqualTo(newerUpdate.recordedAt().toString());

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "latitude"))
                .isEqualTo("-23.551");

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "longitude"))
                .isEqualTo("-46.634");
    }

    @Test
    void shouldRejectLocationWithEqualTimestamp() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        Instant recordedAt = Instant.now().minusSeconds(3);

        DriverLocationUpdate firstUpdate = newUpdate(
                driverId,
                recordedAt,
                -23.5505,
                -46.6333
        );

        DriverLocationUpdate equalTimestampUpdate = newUpdate(
                driverId,
                recordedAt,
                -23.5510,
                -46.6340
        );

        assertThat(locationStore.save(firstUpdate)).isTrue();
        assertThat(locationStore.save(equalTimestampUpdate)).isFalse();

        String snapshotKey =
                RedisDriverLocationStore.snapshotKey(driverId.toString());

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "latitude"))
                .isEqualTo("-23.5505");

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "longitude"))
                .isEqualTo("-46.6333");
    }

    @Test
    void shouldPreserveNewestLocationWhenUpdatesAreConcurrent() throws Exception {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        Instant baseTime = Instant.now().minusSeconds(3);

        int numberOfUpdates = 20;

        List<Callable<Boolean>> updates = new ArrayList<>();

        Instant expectedNewestTimestamp =
                baseTime.plusMillis(numberOfUpdates - 1);

        for (int i = 0; i < numberOfUpdates; i++) {
            Instant recordedAt = baseTime.plusMillis(i);

            DriverLocationUpdate update = newUpdate(
                    driverId,
                    recordedAt,
                    -23.5500 - (i * 0.0001),
                    -46.6300 - (i * 0.0001)
            );

            updates.add(() -> locationStore.save(update));
        }

        try (var executor = Executors.newFixedThreadPool(8)) {
            var results = executor.invokeAll(updates);

            List<Boolean> acceptedResults = new ArrayList<>();

            for (var result : results) {
                acceptedResults.add(result.get());
            }

            assertThat(acceptedResults)
                    .contains(Boolean.TRUE);

            assertThat(acceptedResults.get(numberOfUpdates - 1))
                    .isTrue();
        }

        String snapshotKey =
                RedisDriverLocationStore.snapshotKey(driverId.toString());

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "recordedAt"))
                .isEqualTo(expectedNewestTimestamp.toString());
    }

    @Test
    void shouldNotChangeSnapshotGeoOrLeaseWhenOlderLocationIsRejected() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        Instant recordedAt = Instant.now().minusSeconds(3);

        DriverLocationUpdate newerUpdate = newUpdate(
                driverId,
                recordedAt.plusMillis(200),
                -23.5510,
                -46.6340
        );

        DriverLocationUpdate olderUpdate = newUpdate(
                driverId,
                recordedAt,
                -23.5505,
                -46.6333
        );

        assertThat(locationStore.save(newerUpdate)).isTrue();

        String snapshotKey =
                RedisDriverLocationStore.snapshotKey(driverId.toString());

        // Give the snapshot a controlled TTL so we can verify
        // that a rejected update does not renew its expiration.
        assertThat(redisTemplate.expire(
                snapshotKey,
                Duration.ofSeconds(12)
        )).isTrue();

        Long ttlBefore = redisTemplate.getExpire(snapshotKey);

        Double leaseBefore = redisTemplate.opsForZSet().score(
                RedisDriverLocationStore.LEASE_INDEX_KEY,
                driverId.toString()
        );

        Object latitudeBefore =
                redisTemplate.opsForHash().get(snapshotKey, "latitude");

        Object longitudeBefore =
                redisTemplate.opsForHash().get(snapshotKey, "longitude");

        Object recordedAtBefore =
                redisTemplate.opsForHash().get(snapshotKey, "recordedAt");

        var geoBefore = redisTemplate.opsForGeo().position(
                RedisDriverLocationStore.GEO_INDEX_KEY,
                driverId.toString()
        );

        assertThat(locationStore.save(olderUpdate)).isFalse();

        Long ttlAfter = redisTemplate.getExpire(snapshotKey);

        Double leaseAfter = redisTemplate.opsForZSet().score(
                RedisDriverLocationStore.LEASE_INDEX_KEY,
                driverId.toString()
        );

        assertThat(ttlAfter)
                .isPositive()
                .isLessThanOrEqualTo(ttlBefore);

        assertThat(leaseAfter).isEqualTo(leaseBefore);

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "latitude"))
                .isEqualTo(latitudeBefore);

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "longitude"))
                .isEqualTo(longitudeBefore);

        assertThat(redisTemplate.opsForHash().get(snapshotKey, "recordedAt"))
                .isEqualTo(recordedAtBefore);

        assertThat(redisTemplate.opsForGeo().position(
                RedisDriverLocationStore.GEO_INDEX_KEY,
                driverId.toString()
        )).isEqualTo(geoBefore);
    }

    @Test
    void rateLimiterShouldAllowOnlyOneUpdateWithinInterval() {
        UUID driverId = UUID.randomUUID();
        testDriverId = driverId;

        assertThat(rateLimiter.tryAcquire(
                driverId,
                Duration.ofSeconds(1)
        )).isTrue();

        assertThat(rateLimiter.tryAcquire(
                driverId,
                Duration.ofSeconds(1)
        )).isFalse();
    }

    private DriverLocationUpdate newUpdate(
            UUID driverId,
            Instant recordedAt,
            double latitude,
            double longitude
    ) {
        return new DriverLocationUpdate(
                driverId,
                latitude,
                longitude,
                8.0,
                45.0,
                recordedAt
        );
    }
}
