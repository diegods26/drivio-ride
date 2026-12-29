
package com.drivio.location.application;

import com.drivio.location.application.dto.SubmitDriverLocationCommand;
import com.drivio.location.application.exception.LocationUpdateRejectedException;
import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.location.application.port.out.DriverLocationRateLimiter;
import com.drivio.location.application.port.out.DriverLocationStore;
import com.drivio.location.application.usecase.SubmitDriverLocationService;
import com.drivio.location.domain.policy.LocationFreshnessPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SubmitDriverLocationServiceTest {

    private static final Instant NOW =
            Instant.parse("2026-11-02T12:00:00Z");

    private final UUID driverId = UUID.randomUUID();

    private CurrentOnlineDriverProvider currentDriverProvider;
    private DriverLocationStore locationStore;
    private DriverLocationRateLimiter rateLimiter;
    private SubmitDriverLocationService service;

    @BeforeEach
    void setUp() {
        currentDriverProvider = mock(CurrentOnlineDriverProvider.class);
        locationStore = mock(DriverLocationStore.class);
        rateLimiter = mock(DriverLocationRateLimiter.class);

        when(currentDriverProvider.requireCurrentOnlineDriver("driver@example.com"))
                .thenReturn(driverId);

        when(rateLimiter.tryAcquire(any(), any()))
                .thenReturn(true);

        // O comportamento padrão dos testes representa
        // uma localização aceita pelo Redis.
        when(locationStore.save(any()))
                .thenReturn(true);

        service = new SubmitDriverLocationService(
                currentDriverProvider,
                locationStore,
                rateLimiter,
                new LocationFreshnessPolicy(
                        Duration.ofSeconds(15),
                        Duration.ofSeconds(5)
                ),
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldStoreLocationOnlyForAuthenticatedOnlineDriver() {
        Instant recordedAt = NOW.minusSeconds(2);

        Instant acceptedAt = service.submit(
                "driver@example.com",
                new SubmitDriverLocationCommand(
                        -23.5505,
                        -46.6333,
                        5.0,
                        180.0,
                        recordedAt
                )
        );

        assertThat(acceptedAt).isEqualTo(recordedAt);

        verify(currentDriverProvider)
                .requireCurrentOnlineDriver("driver@example.com");

        verify(rateLimiter)
                .tryAcquire(eq(driverId), eq(Duration.ofSeconds(1)));

        verify(locationStore)
                .save(argThat(update ->
                        update.driverId().equals(driverId)
                ));
    }

    @Test
    void shouldRejectStaleTimestampBeforeCallingAdapters() {
        assertThatThrownBy(() ->
                service.submit(
                        "driver@example.com",
                        new SubmitDriverLocationCommand(
                                -23.5505,
                                -46.6333,
                                5.0,
                                180.0,
                                NOW.minusSeconds(30)
                        )
                )
        ).isInstanceOf(LocationUpdateRejectedException.class);

        verifyNoInteractions(
                currentDriverProvider,
                rateLimiter,
                locationStore
        );
    }

    @Test
    void shouldRejectUpdateWhenDistributedRateLimitIsExceeded() {
        when(rateLimiter.tryAcquire(
                driverId,
                Duration.ofSeconds(1)
        )).thenReturn(false);

        assertThatThrownBy(() ->
                service.submit(
                        "driver@example.com",
                        new SubmitDriverLocationCommand(
                                -23.5505,
                                -46.6333,
                                5.0,
                                180.0,
                                NOW.minusSeconds(1)
                        )
                )
        ).isInstanceOf(LocationUpdateRejectedException.class);

        verifyNoInteractions(locationStore);
    }

    @Test
    void shouldRejectLocationWhenStoreIdentifiesOlderOrEqualTimestamp() {
        when(locationStore.save(any()))
                .thenReturn(false);

        assertThatThrownBy(() ->
                service.submit(
                        "driver@example.com",
                        new SubmitDriverLocationCommand(
                                -23.5505,
                                -46.6333,
                                5.0,
                                180.0,
                                NOW.minusSeconds(2)
                        )
                )
        ).isInstanceOf(LocationUpdateRejectedException.class);

        verify(currentDriverProvider)
                .requireCurrentOnlineDriver("driver@example.com");

        verify(rateLimiter)
                .tryAcquire(eq(driverId), eq(Duration.ofSeconds(1)));

        verify(locationStore)
                .save(argThat(update ->
                        update.driverId().equals(driverId)
                ));
    }
}
