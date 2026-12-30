package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.CheckDriverPresenceUseCase;
import com.drivio.location.application.port.in.RegisterDriverPresenceSessionUseCase;
import com.drivio.location.application.port.in.RemoveDriverPresenceSessionUseCase;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.drivio.location.application.port.in.HeartbeatDriverPresenceSessionUseCase;

import java.io.IOException;
import java.lang.reflect.Type;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@Import(DriverPresenceWebSocketTestConfiguration.class)
class DriverPresenceWebSocketRedisIntegrationTest {

    private static final String DRIVER_EMAIL = "driver@example.com";
    private static final String TOKEN = "integration-token";
    private ThreadPoolTaskScheduler taskScheduler;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String HEARTBEAT_DESTINATION =
            "/app/driver-presence/heartbeat";

    private static final String HEARTBEAT_ACK_DESTINATION =
            "/user/queue/driver-presence/heartbeat-ack";

    private static final String SESSION_KEY_PREFIX =
            "drivio:presence:{drivers}:session:";

    private static final String DRIVER_SESSIONS_KEY_PREFIX =
            "drivio:presence:{drivers}:driver:";

    @LocalServerPort
    private int port;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private AuthenticatedDriverProvider authenticatedDriverProvider;

    @MockitoSpyBean
    private RegisterDriverPresenceSessionUseCase registerUseCase;

    @MockitoSpyBean
    private RemoveDriverPresenceSessionUseCase removeUseCase;

    @Autowired
    private DriverPresenceWebSocketTestConfiguration.StompSubscriptionSignal
            subscriptionSignal;

    @Autowired
    private CheckDriverPresenceUseCase checkPresenceUseCase;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoSpyBean
    private HeartbeatDriverPresenceSessionUseCase heartbeatUseCase;

    private final UUID driverId = UUID.randomUUID();

    private final List<StompSession> sessions =
            new CopyOnWriteArrayList<>();

    private final Set<String> registeredSessionIds =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private WebSocketStompClient stompClient;

    @BeforeEach
    void setUp() {
        Jwt jwt = Jwt.withTokenValue(TOKEN)
                .header("alg", "RS256")
                .subject(DRIVER_EMAIL)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        when(jwtDecoder.decode(TOKEN)).thenReturn(jwt);

        when(authenticatedDriverProvider.requireAuthenticatedDriver(
                DRIVER_EMAIL
        )).thenReturn(driverId);

        taskScheduler = new ThreadPoolTaskScheduler();
        taskScheduler.setPoolSize(1);
        taskScheduler.setThreadNamePrefix("stomp-test-");
        taskScheduler.initialize();

        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setTaskScheduler(taskScheduler);
    }

    @AfterEach
    void tearDown() {
        sessions.forEach(session -> {
            if (session.isConnected()) {
                session.disconnect();
            }
        });

        stompClient.stop();

        if (taskScheduler != null) {
            taskScheduler.shutdown();
        }

        registeredSessionIds.forEach(sessionId ->
                redisTemplate.delete(
                        sessionKey(sessionId)
                )
        );

        redisTemplate.delete(driverSessionsKey());
    }

    @Test
    void shouldKeepDriverPresentUntilLastWebSocketSessionDisconnects()
            throws Exception {

        var registrationOrder = inOrder(registerUseCase);

        ArgumentCaptor<String> firstSessionCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> secondSessionCaptor =
                ArgumentCaptor.forClass(String.class);

        StompSession firstSession = connect();

        registrationOrder.verify(registerUseCase, timeout(5_000))
                .register(
                        eq(DRIVER_EMAIL),
                        firstSessionCaptor.capture()
                );

        String firstServerSessionId = firstSessionCaptor.getValue();
        registeredSessionIds.add(firstServerSessionId);

        assertThat(firstServerSessionId).isNotBlank();
        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();

        StompSession secondSession = connect();

        registrationOrder.verify(registerUseCase, timeout(5_000))
                .register(
                        eq(DRIVER_EMAIL),
                        secondSessionCaptor.capture()
                );

        String secondServerSessionId = secondSessionCaptor.getValue();
        registeredSessionIds.add(secondServerSessionId);

        assertThat(secondServerSessionId)
                .isNotBlank()
                .isNotEqualTo(firstServerSessionId);

        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();

        firstSession.disconnect();

        verify(removeUseCase, timeout(5_000))
                .remove(DRIVER_EMAIL, firstServerSessionId);

        verify(removeUseCase, never())
                .remove(DRIVER_EMAIL, secondServerSessionId);

        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();

        secondSession.disconnect();

        verify(removeUseCase, timeout(5_000))
                .remove(DRIVER_EMAIL, secondServerSessionId);

        assertThat(checkPresenceUseCase.isPresent(driverId)).isFalse();

        verify(authenticatedDriverProvider, times(4))
                .requireAuthenticatedDriver(DRIVER_EMAIL);
    }

    @Test
    void shouldRenewPresenceThroughRealWebSocketAndRedis()
            throws Exception {

        StompSession session = connect();

        String serverSessionId = captureRegisteredSessionId();
        registeredSessionIds.add(serverSessionId);

        String redisSessionKey = sessionKey(serverSessionId);

        awaitRedisSession(redisSessionKey);

        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();

        String previousHeartbeatValue =
                (String) redisTemplate.opsForHash().get(
                        redisSessionKey,
                        "lastHeartbeatAtEpochMilli"
                );

        assertThat(previousHeartbeatValue).isNotNull();

        long previousHeartbeat = Long.parseLong(previousHeartbeatValue);

        CompletableFuture<JsonNode> acknowledgement =
                subscribeToHeartbeatAcknowledgement(
                        session,
                        serverSessionId
                );

        // Ensure the next heartbeat has a strictly newer millisecond timestamp.
        Thread.sleep(20);

        session.send(HEARTBEAT_DESTINATION, "");

        verify(heartbeatUseCase, timeout(5_000))
                .heartbeat(DRIVER_EMAIL, serverSessionId);

        JsonNode response = acknowledgement.get(5, TimeUnit.SECONDS);

        assertThat(response.get("renewed").asBoolean()).isTrue();
        assertThat(response.get("errorCode").isNull()).isTrue();

        String updatedHeartbeatValue =
                (String) redisTemplate.opsForHash().get(
                        redisSessionKey,
                        "lastHeartbeatAtEpochMilli"
                );

        assertThat(updatedHeartbeatValue).isNotNull();
        assertThat(Long.parseLong(updatedHeartbeatValue))
                .isGreaterThan(previousHeartbeat);

        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();
    }

    @Test
    void shouldNotRecreateExpiredSessionWhenHeartbeatIsReceived()
            throws Exception {

        StompSession session = connect();

        String serverSessionId = captureRegisteredSessionId();
        registeredSessionIds.add(serverSessionId);

        String redisSessionKey = sessionKey(serverSessionId);

        awaitRedisSession(redisSessionKey);

        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();

        // Simulate Redis expiring the session key while the WebSocket remains open.
        redisTemplate.expire(
                redisSessionKey,
                Duration.ofMillis(1)
        );

        awaitRedisSessionExpiration(redisSessionKey);

        CompletableFuture<JsonNode> acknowledgement =
                subscribeToHeartbeatAcknowledgement(
                        session,
                        serverSessionId
                );

        Thread.sleep(20);

        session.send(HEARTBEAT_DESTINATION, "");

        verify(heartbeatUseCase, timeout(5_000))
                .heartbeat(DRIVER_EMAIL, serverSessionId);

        JsonNode response = acknowledgement.get(5, TimeUnit.SECONDS);

        assertThat(response.get("renewed").asBoolean()).isFalse();
        assertThat(response.get("errorCode").asText())
                .isEqualTo("PRESENCE_SESSION_NOT_ACTIVE");

        assertThat(redisTemplate.hasKey(redisSessionKey)).isFalse();
        assertThat(checkPresenceUseCase.isPresent(driverId)).isFalse();
    }

    private StompSession connect() throws Exception {
        StompHeaders connectHeaders = new StompHeaders();

        connectHeaders.add(
                "Authorization",
                "Bearer " + TOKEN
        );

        StompSession session = stompClient.connectAsync(
                "ws://localhost:" + port + "/ws/driver-location",
                new WebSocketHttpHeaders(),
                connectHeaders,
                new StompSessionHandlerAdapter() {
                }
        ).get(10, TimeUnit.SECONDS);

        sessions.add(session);

        return session;
    }

    private String captureRegisteredSessionId() {
        ArgumentCaptor<String> sessionIdCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(registerUseCase, timeout(5_000))
                .register(
                        eq(DRIVER_EMAIL),
                        sessionIdCaptor.capture()
                );

        return sessionIdCaptor.getValue();
    }

    private CompletableFuture<JsonNode> subscribeToHeartbeatAcknowledgement(
            StompSession session,
            String serverSessionId
    ) throws Exception {

        CompletableFuture<JsonNode> acknowledgement = new CompletableFuture<>();

        CompletableFuture<Void> subscriptionProcessed =
                subscriptionSignal.expect(serverSessionId);

        session.subscribe(
                HEARTBEAT_ACK_DESTINATION,
                new StompFrameHandler() {

                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return String.class;
                    }

                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        try {
                            JsonNode json = objectMapper.readTree((String) payload);
                            acknowledgement.complete(json);
                        } catch (Exception exception) {
                            acknowledgement.completeExceptionally(exception);
                        }
                    }
                }
        );

        subscriptionSignal.await(serverSessionId, subscriptionProcessed);

        return acknowledgement;
    }

    private void awaitRedisSession(String redisSessionKey)
            throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < deadline) {
            if (Boolean.TRUE.equals(
                    redisTemplate.hasKey(redisSessionKey)
            )) {
                return;
            }

            Thread.sleep(10);
        }

        throw new AssertionError(
                "Redis session was not registered: " + redisSessionKey
        );
    }

    private void awaitRedisSessionExpiration(String redisSessionKey)
            throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < deadline) {
            if (!Boolean.TRUE.equals(
                    redisTemplate.hasKey(redisSessionKey)
            )) {
                return;
            }

            Thread.sleep(10);
        }

        throw new AssertionError(
                "Redis session did not expire: " + redisSessionKey
        );
    }

    private String sessionKey(String sessionId) {
        return SESSION_KEY_PREFIX + sessionId;
    }

    private String driverSessionsKey() {
        return DRIVER_SESSIONS_KEY_PREFIX
                + driverId
                + ":sessions";
    }
}
