package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.location.application.port.out.DriverLocationStore;
import com.drivio.location.domain.policy.LocationFreshnessPolicy;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Clock;
import java.time.Instant;

@Repository
public class RedisDriverLocationStore implements DriverLocationStore {

    static final String GEO_INDEX_KEY = "drivio:location:{drivers}:geo";
    static final String LEASE_INDEX_KEY = "drivio:location:{drivers}:leases";
    static final Duration LOCATION_TTL = Duration.ofSeconds(20);
    private static final String UPDATE_AND_CLEAN_SCRIPT = """
            local expired = redis.call('ZRANGEBYSCORE', KEYS[2], '-inf', ARGV[1])
            for _, member in ipairs(expired) do
                redis.call('ZREM', KEYS[1], member)
                redis.call('DEL', ARGV[7] .. member)
                redis.call('ZREM', KEYS[2], member)
            end
            local member = ARGV[4]
            redis.call('GEOADD', KEYS[1], ARGV[2], ARGV[3], member)
            local snapshot = ARGV[7] .. member
            redis.call('HSET', snapshot,
                'latitude', ARGV[3], 'longitude', ARGV[2],
                'speed', ARGV[5], 'heading', ARGV[6], 'recordedAt', ARGV[8])
            redis.call('EXPIRE', snapshot, ARGV[9])
            redis.call('ZADD', KEYS[2], ARGV[10], member)
            return #expired
            """;

    private static final String CLEAN_EXPIRED_SCRIPT = """
            local expired = redis.call('ZRANGEBYSCORE', KEYS[2], '-inf', ARGV[1])
            for _, member in ipairs(expired) do
                redis.call('ZREM', KEYS[1], member)
                redis.call('DEL', ARGV[2] .. member)
                redis.call('ZREM', KEYS[2], member)
            end
            return #expired
            """;

    private final StringRedisTemplate redisTemplate;
    private final Clock clock;
    private final LocationFreshnessPolicy freshnessPolicy;
    private final DefaultRedisScript<Long> updateScript =
            new DefaultRedisScript<>(UPDATE_AND_CLEAN_SCRIPT, Long.class);
    private final DefaultRedisScript<Long> cleanupScript =
            new DefaultRedisScript<>(CLEAN_EXPIRED_SCRIPT, Long.class);

    public RedisDriverLocationStore(
            StringRedisTemplate redisTemplate,
            Clock clock,
            LocationFreshnessPolicy freshnessPolicy
    ) {
        this.redisTemplate = redisTemplate;
        this.clock = clock;
        this.freshnessPolicy = freshnessPolicy;
    }

    @Override
    public void save(DriverLocationUpdate location) {
        String driverId = location.driverId().toString();
        Instant now = clock.instant();
        Instant expiresAt = location.recordedAt().plus(freshnessPolicy.maximumAge());
        long remainingSeconds = remainingTtlSeconds(now, expiresAt);
        if (remainingSeconds < 1) {
            throw new IllegalArgumentException("Location expired before it could be stored");
        }
        redisTemplate.execute(
            updateScript,
            java.util.List.of(GEO_INDEX_KEY, LEASE_INDEX_KEY),
                Long.toString(clock.instant().getEpochSecond()),
            Double.toString(location.longitude()),
            Double.toString(location.latitude()),
            driverId,
            Double.toString(location.speedMetersPerSecond()),
            Double.toString(location.heading()),
            "drivio:location:driver:",
            location.recordedAt().toString(),
            Long.toString(Math.min(LOCATION_TTL.toSeconds(), remainingSeconds)),
            Long.toString(expiresAt.getEpochSecond())
        );
        }

        public long removeExpired(Instant now) {
        Long removed = redisTemplate.execute(
            cleanupScript,
            java.util.List.of(GEO_INDEX_KEY, LEASE_INDEX_KEY),
            Long.toString(now.getEpochSecond()),
            "drivio:location:driver:"
        );
        return removed == null ? 0 : removed;
    }

        public static String snapshotKey(String driverId) {
        return "drivio:location:driver:" + driverId;
    }

        static long remainingTtlSeconds(Instant now, Instant expiresAt) {
            return Duration.between(now, expiresAt).toSeconds();
        }
}
