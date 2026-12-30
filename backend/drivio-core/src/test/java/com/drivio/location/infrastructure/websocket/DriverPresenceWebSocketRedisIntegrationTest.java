package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.CheckDriverPresenceUseCase;
import com.drivio.location.application.port.in.RegisterDriverPresenceSessionUseCase;
import com.drivio.location.application.port.in.RemoveDriverPresenceSessionUseCase;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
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

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class DriverPresenceWebSocketRedisIntegrationTest {

    private static final String DRIVER_EMAIL = "driver@example.com";
    private static final String TOKEN = "integration-token";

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
    private CheckDriverPresenceUseCase checkPresenceUseCase;

    @Autowired
    private StringRedisTemplate redisTemplate;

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

        stompClient = new WebSocketStompClient(
                new StandardWebSocketClient()
        );
    }

    @AfterEach
    void tearDown() {
        sessions.forEach(session -> {
            if (session.isConnected()) {
                session.disconnect();
            }
        });

        stompClient.stop();

        registeredSessionIds.forEach(sessionId ->
                redisTemplate.delete(
                        "drivio:presence:{drivers}:session:" + sessionId
                )
        );

        redisTemplate.delete(
                "drivio:presence:{drivers}:driver:"
                        + driverId
                        + ":sessions"
        );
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

        // Disconnect only the first WebSocket session.
        firstSession.disconnect();

        verify(removeUseCase, timeout(5_000))
                .remove(DRIVER_EMAIL, firstServerSessionId);

        verify(removeUseCase, never())
                .remove(DRIVER_EMAIL, secondServerSessionId);

        // The second session must keep the driver present in Redis.
        assertThat(checkPresenceUseCase.isPresent(driverId)).isTrue();

        // Disconnect the last remaining session.
        secondSession.disconnect();

        verify(removeUseCase, timeout(5_000))
                .remove(DRIVER_EMAIL, secondServerSessionId);

        // No active sessions remain.
        assertThat(checkPresenceUseCase.isPresent(driverId)).isFalse();

        verify(authenticatedDriverProvider, times(4))
                .requireAuthenticatedDriver(DRIVER_EMAIL);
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
}
