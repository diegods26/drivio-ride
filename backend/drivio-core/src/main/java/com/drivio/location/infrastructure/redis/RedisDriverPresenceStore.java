
package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.port.out.DriverPresenceStore;
import com.drivio.location.domain.model.DriverPresenceSession;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Repository
public class RedisDriverPresenceStore implements DriverPresenceStore {

    private static final String SESSION_KEY_PREFIX =
            "drivio:presence:{drivers}:session:";

    private static final String DRIVER_SESSIONS_KEY_PREFIX =
            "drivio:presence:{drivers}:driver:";

    private static final String DRIVER_SESSIONS_KEY_SUFFIX =
            ":sessions";

    private static final String REGISTER_SESSION_SCRIPT = """
            if redis.call('EXISTS', KEYS[1]) == 1 then
                return 0
            end

            redis.call(
                'HSET',
                KEYS[1],
                'driverId', ARGV[1],
                'connectedAt', ARGV[2],
                'lastHeartbeatAt', ARGV[3],
                'expiresAt', ARGV[4],
                'lastHeartbeatAtEpochMilli', ARGV[5],
                'expiresAtEpochMilli', ARGV[6]
            )

            redis.call('PEXPIRE', KEYS[1], ARGV[7])

            redis.call(
                'ZADD',
                KEYS[2],
                ARGV[6],
                ARGV[8]
            )

            return 1
            """;

    private static final String RENEW_SESSION_SCRIPT = """
            if redis.call('EXISTS', KEYS[1]) == 0 then
                return 0
            end

            local owner = redis.call(
                'HGET',
                KEYS[1],
                'driverId'
            )

            if owner ~= ARGV[1] then
                return 0
            end

            local currentExpiry = redis.call(
                'HGET',
                KEYS[1],
                'expiresAtEpochMilli'
            )

            if not currentExpiry
                or tonumber(currentExpiry) <= tonumber(ARGV[2]) then
                return 0
            end

            local lastHeartbeat = redis.call(
                'HGET',
                KEYS[1],
                'lastHeartbeatAtEpochMilli'
            )

            if not lastHeartbeat
                or tonumber(ARGV[2]) <= tonumber(lastHeartbeat) then
                return 0
            end

            local indexedExpiry = redis.call(
                'ZSCORE',
                KEYS[2],
                ARGV[3]
            )

            if not indexedExpiry
                or tonumber(indexedExpiry) <= tonumber(ARGV[2]) then
                return 0
            end

            redis.call(
                'HSET',
                KEYS[1],
                'lastHeartbeatAt', ARGV[4],
                'expiresAt', ARGV[5],
                'lastHeartbeatAtEpochMilli', ARGV[2],
                'expiresAtEpochMilli', ARGV[6]
            )

            redis.call('PEXPIRE', KEYS[1], ARGV[7])

            redis.call(
                'ZADD',
                KEYS[2],
                ARGV[6],
                ARGV[3]
            )

            return 1
            """;

    private static final String REMOVE_SESSION_SCRIPT = """
            local owner = redis.call(
                'HGET',
                KEYS[1],
                'driverId'
            )

            if owner and owner ~= ARGV[1] then
                return 0
            end

            if owner == ARGV[1] then
                redis.call('DEL', KEYS[1])
            end

            redis.call('ZREM', KEYS[2], ARGV[2])

            return 1
            """;

    private static final String CHECK_PRESENCE_SCRIPT = """
        local expectedMembers = #ARGV - 1
        local actualMembers = redis.call('ZCARD', KEYS[1])

        -- The index changed after Java read its members.
        -- Retry with a fresh snapshot instead of using incomplete data.
        if actualMembers ~= expectedMembers then
            return -1
        end

        local activeSessions = 0

        for i = 1, expectedMembers do
            local sessionId = ARGV[i + 1]
            local sessionKey = KEYS[i + 1]

            local indexedExpiry = redis.call(
                'ZSCORE',
                KEYS[1],
                sessionId
            )

            if not indexedExpiry then
                return -1
            end

            local exists = redis.call('EXISTS', sessionKey)

            if exists == 1 then
                local owner = redis.call(
                    'HGET',
                    sessionKey,
                    'driverId'
                )

                local sessionExpiry = redis.call(
                    'HGET',
                    sessionKey,
                    'expiresAtEpochMilli'
                )

                local valid =
                    owner ~= false
                    and sessionExpiry ~= false
                    and owner ~= nil
                    and sessionExpiry ~= nil
                    and owner ~= ''
                    and tonumber(indexedExpiry) > tonumber(ARGV[1])
                    and tonumber(sessionExpiry) > tonumber(ARGV[1])

                if valid then
                    activeSessions = activeSessions + 1
                else
                    redis.call('ZREM', KEYS[1], sessionId)
                end
            else
                -- Remove orphaned index entry.
                redis.call('ZREM', KEYS[1], sessionId)
            end
        end

        return activeSessions
        """;

    private final StringRedisTemplate redisTemplate;

    private final DefaultRedisScript<Long> registerScript =
            new DefaultRedisScript<>(
                    REGISTER_SESSION_SCRIPT,
                    Long.class
            );

    private final DefaultRedisScript<Long> renewScript =
            new DefaultRedisScript<>(
                    RENEW_SESSION_SCRIPT,
                    Long.class
            );

    private final DefaultRedisScript<Long> removeScript =
            new DefaultRedisScript<>(
                    REMOVE_SESSION_SCRIPT,
                    Long.class
            );

    private final DefaultRedisScript<Long> checkPresenceScript =
            new DefaultRedisScript<>(
                    CHECK_PRESENCE_SCRIPT,
                    Long.class
            );

    public RedisDriverPresenceStore(
            StringRedisTemplate redisTemplate
    ) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean register(
            DriverPresenceSession session,
            Duration ttl
    ) {
        Objects.requireNonNull(session, "Session is required");

        long ttlMillis = requirePositiveTtl(ttl);

        long expectedExpiration = session.lastHeartbeatAt()
                .plus(ttl)
                .toEpochMilli();

        if (session.expiresAt().toEpochMilli() != expectedExpiration) {
            throw new IllegalArgumentException(
                    "Session expiration must match its heartbeat and TTL"
            );
        }

        String sessionKey = sessionKey(session.sessionId());

        String driverSessionsKey =
                driverSessionsKey(session.driverId());

        Long result = redisTemplate.execute(
                registerScript,
                List.of(sessionKey, driverSessionsKey),
                session.driverId().toString(),
                session.connectedAt().toString(),
                session.lastHeartbeatAt().toString(),
                session.expiresAt().toString(),
                Long.toString(
                        session.lastHeartbeatAt().toEpochMilli()
                ),
                Long.toString(
                        session.expiresAt().toEpochMilli()
                ),
                Long.toString(ttlMillis),
                session.sessionId()
        );

        return Long.valueOf(1L).equals(result);
    }

    @Override
    public boolean renew(
            UUID driverId,
            String sessionId,
            Instant heartbeatAt,
            Duration ttl
    ) {
        Objects.requireNonNull(driverId, "Driver id is required");
        Objects.requireNonNull(heartbeatAt, "Heartbeat is required");

        requireSessionId(sessionId);

        long ttlMillis = requirePositiveTtl(ttl);

        Instant expiresAt = heartbeatAt.plus(ttl);

        Long result = redisTemplate.execute(
                renewScript,
                List.of(
                        sessionKey(sessionId),
                        driverSessionsKey(driverId)
                ),
                driverId.toString(),
                Long.toString(heartbeatAt.toEpochMilli()),
                sessionId,
                heartbeatAt.toString(),
                expiresAt.toString(),
                Long.toString(expiresAt.toEpochMilli()),
                Long.toString(ttlMillis)
        );

        return Long.valueOf(1L).equals(result);
    }

    @Override
    public void remove(
            UUID driverId,
            String sessionId
    ) {
        Objects.requireNonNull(driverId, "Driver id is required");

        requireSessionId(sessionId);

        redisTemplate.execute(
                removeScript,
                List.of(
                        sessionKey(sessionId),
                        driverSessionsKey(driverId)
                ),
                driverId.toString(),
                sessionId
        );
    }

    @Override
    public boolean hasActiveSession(
            UUID driverId,
            Instant now
    ) {
        Objects.requireNonNull(driverId, "Driver id is required");
        Objects.requireNonNull(now, "Current timestamp is required");

        String indexKey = driverSessionsKey(driverId);
        long nowEpochMilli = now.toEpochMilli();

        /*
         * The initial ZSET read discovers the session IDs.
         * The Lua script receives every corresponding session key
         * explicitly, preserving Redis Cluster compatibility.
         *
         * If the index changes between discovery and validation,
         * the script returns -1 and we retry with a fresh snapshot.
         */
        int maxAttempts = 5;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {

            Set<String> sessionIds =
                    redisTemplate.opsForZSet().range(indexKey, 0, -1);

            if (sessionIds == null) {
                sessionIds = Set.of();
            }

            List<String> keys = new java.util.ArrayList<>();
            keys.add(indexKey);

            List<String> arguments = new java.util.ArrayList<>();
            arguments.add(Long.toString(nowEpochMilli));

            for (String sessionId : sessionIds) {
                keys.add(sessionKey(sessionId));
                arguments.add(sessionId);
            }

            Long result = redisTemplate.execute(
                    checkPresenceScript,
                    keys,
                    arguments.toArray(String[]::new)
            );

            if (result == null) {
                return false;
            }

            if (result >= 0) {
                return result > 0;
            }
        }

        /*
         * Under sustained concurrent index changes, fail closed:
         * do not declare the driver present using an unverified snapshot.
         */
        return false;
    }

    static String sessionKey(String sessionId) {
        requireSessionId(sessionId);
        return SESSION_KEY_PREFIX + sessionId;
    }

    static String driverSessionsKey(UUID driverId) {
        Objects.requireNonNull(driverId, "Driver id is required");

        return DRIVER_SESSIONS_KEY_PREFIX
                + driverId
                + DRIVER_SESSIONS_KEY_SUFFIX;
    }

    private static long requirePositiveTtl(Duration ttl) {
        Objects.requireNonNull(ttl, "TTL is required");

        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException(
                    "TTL must be positive"
            );
        }

        long ttlMillis = ttl.toMillis();

        if (ttlMillis < 1) {
            throw new IllegalArgumentException(
                    "TTL must be at least one millisecond"
            );
        }

        return ttlMillis;
    }

    private static void requireSessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Session id is required"
            );
        }
    }
}
