package com.drivio.location.infrastructure.websocket;

import com.drivio.location.application.port.in.RegisterDriverPresenceSessionUseCase;
import com.drivio.location.application.port.in.RemoveDriverPresenceSessionUseCase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class DriverPresenceWebSocketIntegrationTest {

    private static final String DRIVER_EMAIL = "driver@example.com";
    private static final String TOKEN = "integration-token";

    @LocalServerPort
    private int port;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private RegisterDriverPresenceSessionUseCase registerUseCase;

    @MockitoBean
    private RemoveDriverPresenceSessionUseCase removeUseCase;

    private WebSocketStompClient stompClient;

    private final List<StompSession> sessions =
            new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        Jwt jwt = Jwt.withTokenValue(TOKEN)
                .header("alg", "RS256")
                .subject(DRIVER_EMAIL)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        when(jwtDecoder.decode(TOKEN)).thenReturn(jwt);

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
    }

    @Test
    void shouldRegisterAndRemoveOnlyTheDisconnectedSession()
            throws Exception {

        ArgumentCaptor<String> firstSessionCaptor =
                ArgumentCaptor.forClass(String.class);

        ArgumentCaptor<String> secondSessionCaptor =
                ArgumentCaptor.forClass(String.class);

        StompSession firstSession = connect();

        verify(registerUseCase, timeout(5_000))
                .register(
                        eq(DRIVER_EMAIL),
                        firstSessionCaptor.capture()
                );

        String firstServerSessionId = firstSessionCaptor.getValue();

        assertThat(firstServerSessionId).isNotBlank();

        StompSession secondSession = connect();

        verify(registerUseCase, timeout(5_000).times(2))
                .register(
                        eq(DRIVER_EMAIL),
                        secondSessionCaptor.capture()
                );

        List<String> registeredSessionIds =
                secondSessionCaptor.getAllValues();

        assertThat(registeredSessionIds)
                .hasSize(2)
                .doesNotHaveDuplicates();

        String secondServerSessionId =
                registeredSessionIds.get(1);

        assertThat(secondServerSessionId)
                .isNotBlank()
                .isNotEqualTo(firstServerSessionId);

        firstSession.disconnect();

        verify(removeUseCase, timeout(5_000))
                .remove(DRIVER_EMAIL, firstServerSessionId);

        verify(removeUseCase, never())
                .remove(DRIVER_EMAIL, secondServerSessionId);

        secondSession.disconnect();

        verify(removeUseCase, timeout(5_000))
                .remove(DRIVER_EMAIL, secondServerSessionId);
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
