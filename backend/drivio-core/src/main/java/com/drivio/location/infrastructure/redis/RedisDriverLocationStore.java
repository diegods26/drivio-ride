package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.location.application.port.out.DriverLocationStore;
import com.drivio.location.domain.policy.LocationFreshnessPolicy;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Repository
public class RedisDriverLocationStore implements DriverLocationStore {

    static final String GEO_INDEX_KEY = "drivio:location:{drivers}:geo";
    static final String LEASE_INDEX_KEY = "drivio:location:{drivers}:leases";

    private static final String SNAPSHOT_KEY_PREFIX =
            "drivio:location:driver:";

    static final Duration LOCATION_TTL = Duration.ofSeconds(20);

    /*
     * The update and expiration cleanup execute atomically.
     *
     * Return values:
     * 1 = location successfully updated
     * 0 = incoming location is older than or equal to the stored location
     */
    private static final String UPDATE_AND_CLEAN_SCRIPT = """
            local expired = redis.call(
                'ZRANGEBYSCORE',
                KEYS[2],
                '-inf',
                ARGV[1]
            )

            for _, member in ipairs(expired) do
                -- Do not remove the current driver's snapshot before
                -- comparing timestamps. Its lease may have expired
                -- slightly earlier due to second-level precision.
                if member ~= ARGV[4] then
                    redis.call('ZREM', KEYS[1], member)
                    redis.call('DEL', ARGV[7] .. member)
                    redis.call('ZREM', KEYS[2], member)
                end
            end

            local member = ARGV[4]
            local snapshot = ARGV[7] .. member

            local incomingSeconds = tonumber(ARGV[11])
            local incomingNanos = tonumber(ARGV[12])

            local storedSeconds = redis.call(
                'HGET',
                snapshot,
                'recordedAtEpochSecond'
            )

            local storedNanos = redis.call(
                'HGET',
                snapshot,
                'recordedAtNano'
            )

            if storedSeconds and storedNanos then
                local currentSeconds = tonumber(storedSeconds)
                local currentNanos = tonumber(storedNanos)

                if currentSeconds > incomingSeconds then
                    return 0
                end

                if currentSeconds == incomingSeconds
                    and currentNanos >= incomingNanos then
                    return 0
                end

            else
                -- Backward compatibility for snapshots created before
                -- recordedAtEpochSecond and recordedAtNano existed.
                local storedRecordedAt = redis.call(
                    'HGET',
                    snapshot,
                    'recordedAt'
                )

                if storedRecordedAt then
                    local function normalizeInstant(value)
                        local datePart, fractionPart = string.match(
                            value,
                            "^(%d%d%d%d%-%d%d%-%d%dT%d%d:%d%d:%d%d)(%.?%d*)Z$"
                        )

                        if not datePart then
                            return nil
                        end

                        local fraction = fractionPart

                        if string.sub(fraction, 1, 1) == "." then
                            fraction = string.sub(fraction, 2)
                        end

                        if #fraction > 9 then
                            return nil
                        end

                        fraction = fraction
                            .. string.rep("0", 9 - #fraction)

                        return datePart .. "." .. fraction .. "Z"
                    end

                    local storedNormalized =
                        normalizeInstant(storedRecordedAt)

                    local incomingNormalized =
                        normalizeInstant(ARGV[8])

                    -- If a legacy timestamp cannot be interpreted safely,
                    -- reject the update rather than risk overwriting
                    -- a potentially newer position.
                    if not storedNormalized or not incomingNormalized then
                        return 0
                    end

                    if storedNormalized >= incomingNormalized then
                        return 0
                    end
                end
            end

            redis.call(
                'GEOADD',
                KEYS[1],
                ARGV[2],
                ARGV[3],
                member
            )

            redis.call(
                'HSET',
                snapshot,
                'latitude', ARGV[3],
                'longitude', ARGV[2],
                'speed', ARGV[5],
                'heading', ARGV[6],
                'recordedAt', ARGV[8],
                'recordedAtEpochSecond', ARGV[11],
                'recordedAtNano', ARGV[12]
            )

            redis.call('EXPIRE', snapshot, ARGV[9])

            redis.call(
                'ZADD',
                KEYS[2],
                ARGV[10],
                member
            )

            return 1
            """;

    private static final String CLEAN_EXPIRED_SCRIPT = """
            local expired = redis.call(
                'ZRANGEBYSCORE',
                KEYS[2],
                '-inf',
                ARGV[1]
            )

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
    public boolean save(DriverLocationUpdate location) {
        String driverId = location.driverId().toString();

        Instant now = clock.instant();
        Instant recordedAt = location.recordedAt();

        Instant expiresAt = recordedAt.plus(
                freshnessPolicy.maximumAge()
        );

        long remainingSeconds = remainingTtlSeconds(now, expiresAt);

        if (remainingSeconds < 1) {
            throw new IllegalArgumentException(
                    "Location expired before it could be stored"
            );
        }

        Long result = redisTemplate.execute(
                updateScript,
                List.of(GEO_INDEX_KEY, LEASE_INDEX_KEY),
                Long.toString(now.getEpochSecond()),
                Double.toString(location.longitude()),
                Double.toString(location.latitude()),
                driverId,
                Double.toString(location.speedMetersPerSecond()),
                Double.toString(location.heading()),
                SNAPSHOT_KEY_PREFIX,
                recordedAt.toString(),
                Long.toString(
                        Math.min(
                                LOCATION_TTL.toSeconds(),
                                remainingSeconds
                        )
                ),
                Long.toString(expiresAt.getEpochSecond()),
                Long.toString(recordedAt.getEpochSecond()),
                Long.toString(recordedAt.getNano())
        );

        return Long.valueOf(1L).equals(result);
    }

    public long removeExpired(Instant now) {
        Long removed = redisTemplate.execute(
                cleanupScript,
                List.of(GEO_INDEX_KEY, LEASE_INDEX_KEY),
                Long.toString(now.getEpochSecond()),
                SNAPSHOT_KEY_PREFIX
        );

        return removed == null ? 0 : removed;
    }

    public static String snapshotKey(String driverId) {
        return SNAPSHOT_KEY_PREFIX + driverId;
    }

    static long remainingTtlSeconds(
            Instant now,
            Instant expiresAt
    ) {
        return Duration.between(now, expiresAt).toSeconds();
    }
}
