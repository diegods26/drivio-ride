
package com.drivio.location.infrastructure.redis;

import com.drivio.location.application.port.out.DriverPresenceStore;
import com.drivio.location.domain.model.DriverPresenceSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class RedisDriverPresenceIntegrationTest {

    private static final Duration SESSION_TTL =
            Duration.ofSeconds(30);

    private final Set<UUID> testDriverIds = new HashSet<>();
    private final Set<String> testSessionIds = new HashSet<>();

    @Autowired
    private DriverPresenceStore presenceStore;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @AfterEach
    void cleanUpOnlyTestKeys() {
        testSessionIds.forEach(sessionId ->
                redisTemplate.delete(
                        RedisDriverPresenceStore.sessionKey(sessionId)
                )
        );

        testDriverIds.forEach(driverId ->
                redisTemplate.delete(
                        RedisDriverPresenceStore.driverSessionsKey(driverId)
                )
        );
    }

    @Test
    void shouldRegisterSessionAndMakeDriverPresent() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isTrue();

        String sessionKey =
                RedisDriverPresenceStore.sessionKey(session.sessionId());

        assertThat(redisTemplate.hasKey(sessionKey)).isTrue();

        assertThat(redisTemplate.getExpire(sessionKey))
                .isBetween(1L, SESSION_TTL.toSeconds());
    }

    @Test
    void shouldRejectDuplicateSessionRegistration() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isFalse();

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isTrue();
    }

    @Test
    void shouldRenewExistingSessionAndExtendExpiration() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        Instant heartbeatAt =
                session.lastHeartbeatAt().plusSeconds(5);

        assertThat(presenceStore.renew(
                driverId,
                session.sessionId(),
                heartbeatAt,
                SESSION_TTL
        )).isTrue();

        Double expirationScore =
                redisTemplate.opsForZSet().score(
                        RedisDriverPresenceStore.driverSessionsKey(driverId),
                        session.sessionId()
                );

        assertThat(expirationScore)
                .isEqualTo(
                        (double) heartbeatAt
                                .plus(SESSION_TTL)
                                .toEpochMilli()
                );
    }

    @Test
    void shouldRejectHeartbeatFromAnotherDriver() {
        UUID ownerDriverId = UUID.randomUUID();
        UUID anotherDriverId = UUID.randomUUID();

        DriverPresenceSession session =
                newSession(ownerDriverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        assertThat(presenceStore.renew(
                anotherDriverId,
                session.sessionId(),
                session.lastHeartbeatAt().plusSeconds(5),
                SESSION_TTL
        )).isFalse();

        assertThat(presenceStore.hasActiveSession(
                ownerDriverId,
                Instant.now()
        )).isTrue();
    }

    @Test
    void shouldRejectHeartbeatOlderThanOrEqualToLastHeartbeat() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        assertThat(presenceStore.renew(
                driverId,
                session.sessionId(),
                session.lastHeartbeatAt(),
                SESSION_TTL
        )).isFalse();

        assertThat(presenceStore.renew(
                driverId,
                session.sessionId(),
                session.lastHeartbeatAt().minusSeconds(1),
                SESSION_TTL
        )).isFalse();
    }

    @Test
    void shouldNotResurrectExpiredSession() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        redisTemplate.opsForZSet().add(
                RedisDriverPresenceStore.driverSessionsKey(driverId),
                session.sessionId(),
                Instant.now().minusMillis(1).toEpochMilli()
        );

        assertThat(presenceStore.renew(
                driverId,
                session.sessionId(),
                Instant.now().plusSeconds(1),
                SESSION_TTL
        )).isFalse();

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isFalse();
    }

    @Test
    void shouldRemoveOnlySessionOwnedByDriverAndBeIdempotent() {
        UUID ownerDriverId = UUID.randomUUID();
        UUID anotherDriverId = UUID.randomUUID();

        DriverPresenceSession session = newSession(ownerDriverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        presenceStore.remove(anotherDriverId, session.sessionId());

        assertThat(presenceStore.hasActiveSession(
                ownerDriverId,
                Instant.now()
        )).isTrue();

        presenceStore.remove(ownerDriverId, session.sessionId());
        presenceStore.remove(ownerDriverId, session.sessionId());

        assertThat(presenceStore.hasActiveSession(
                ownerDriverId,
                Instant.now()
        )).isFalse();
    }

    @Test
    void shouldKeepDriverPresentWhileAnotherSessionIsActive() {
        UUID driverId = UUID.randomUUID();

        DriverPresenceSession firstSession = newSession(driverId);
        DriverPresenceSession secondSession = newSession(driverId);

        assertThat(presenceStore.register(firstSession, SESSION_TTL))
                .isTrue();

        assertThat(presenceStore.register(secondSession, SESSION_TTL))
                .isTrue();

        presenceStore.remove(driverId, firstSession.sessionId());

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isTrue();

        presenceStore.remove(driverId, secondSession.sessionId());

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isFalse();
    }

    @Test
    void shouldRemoveExpiredReferencesWhenCheckingPresence() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        redisTemplate.opsForZSet().add(
                RedisDriverPresenceStore.driverSessionsKey(driverId),
                session.sessionId(),
                Instant.now().minusSeconds(1).toEpochMilli()
        );

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isFalse();

        assertThat(redisTemplate.opsForZSet().score(
                RedisDriverPresenceStore.driverSessionsKey(driverId),
                session.sessionId()
        )).isNull();
    }

    @Test
    void shouldNotConsiderDriverPresentWhenSessionKeyWasDeleted() {
        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        assertThat(presenceStore.register(session, SESSION_TTL))
                .isTrue();

        String sessionKey =
                RedisDriverPresenceStore.sessionKey(session.sessionId());

        redisTemplate.delete(sessionKey);

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isFalse();

        assertThat(redisTemplate.opsForZSet().score(
                RedisDriverPresenceStore.driverSessionsKey(driverId),
                session.sessionId()
        )).isNull();
    }

    @Test
    void shouldKeepDriverPresentWhenOneOfMultipleSessionKeysIsDeleted() {
        UUID driverId = UUID.randomUUID();

        DriverPresenceSession firstSession = newSession(driverId);
        DriverPresenceSession secondSession = newSession(driverId);

        assertThat(presenceStore.register(firstSession, SESSION_TTL))
                .isTrue();

        assertThat(presenceStore.register(secondSession, SESSION_TTL))
                .isTrue();

        redisTemplate.delete(
                RedisDriverPresenceStore.sessionKey(
                        firstSession.sessionId()
                )
        );

        assertThat(presenceStore.hasActiveSession(
                driverId,
                Instant.now()
        )).isTrue();

        assertThat(redisTemplate.opsForZSet().score(
                RedisDriverPresenceStore.driverSessionsKey(driverId),
                firstSession.sessionId()
        )).isNull();
    }

    @Test
    void shouldAllowOnlyOneConcurrentRegistrationForSameSessionId()
            throws Exception {

        UUID driverId = UUID.randomUUID();
        DriverPresenceSession session = newSession(driverId);

        int numberOfThreads = 10;

        java.util.concurrent.ExecutorService executor =
                java.util.concurrent.Executors.newFixedThreadPool(
                        numberOfThreads
                );

        java.util.concurrent.CountDownLatch ready =
                new java.util.concurrent.CountDownLatch(numberOfThreads);

        java.util.concurrent.CountDownLatch start =
                new java.util.concurrent.CountDownLatch(1);

        try {
            java.util.List<java.util.concurrent.Future<Boolean>> futures =
                    new java.util.ArrayList<>();

            for (int i = 0; i < numberOfThreads; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    return presenceStore.register(
                            session,
                            SESSION_TTL
                    );
                }));
            }

            ready.await();
            start.countDown();

            long successfulRegistrations = 0;

            for (java.util.concurrent.Future<Boolean> future : futures) {
                if (future.get()) {
                    successfulRegistrations++;
                }
            }

            assertThat(successfulRegistrations).isEqualTo(1);

            assertThat(presenceStore.hasActiveSession(
                    driverId,
                    Instant.now()
            )).isTrue();

        } finally {
            executor.shutdownNow();
        }
    }

    private DriverPresenceSession newSession(UUID driverId) {
        Instant connectedAt = Instant.now();
        String sessionId = UUID.randomUUID().toString();

        testDriverIds.add(driverId);
        testSessionIds.add(sessionId);

        return new DriverPresenceSession(
                sessionId,
                driverId,
                connectedAt,
                connectedAt,
                connectedAt.plus(SESSION_TTL)
        );
    }
}
