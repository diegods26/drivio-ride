package com.drivio.location.domain;

import com.drivio.location.domain.model.DriverLocation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DriverLocationTest {

    @Test
    void shouldAcceptValidCoordinateAndNormalizeHeading() {
        Instant timestamp = Instant.parse("2026-11-02T12:00:00Z");

        DriverLocation location = new DriverLocation(
                UUID.randomUUID(), -23.5505, -46.6333, 12.5, 370.0, timestamp
        );

        assertThat(location.heading()).isEqualTo(10.0);
        assertThat(location.latitude()).isEqualTo(-23.5505);
    }

    @Test
    void shouldRejectCoordinatesOutsideEarthBounds() {
        assertThatThrownBy(() -> new DriverLocation(
                UUID.randomUUID(), 91.0, 0.0, 0.0, 0.0, Instant.now()
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new DriverLocation(
                UUID.randomUUID(), 0.0, -181.0, 0.0, 0.0, Instant.now()
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectInvalidSpeedAndHeading() {
        assertThatThrownBy(() -> new DriverLocation(
                UUID.randomUUID(), 0.0, 0.0, -1.0, 0.0, Instant.now()
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new DriverLocation(
                UUID.randomUUID(), 0.0, 0.0, 0.0, Double.NaN, Instant.now()
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
