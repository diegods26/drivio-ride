package com.drivio.location.domain;

import com.drivio.location.domain.policy.LocationFreshnessPolicy;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LocationFreshnessPolicyTest {

    private final LocationFreshnessPolicy policy = new LocationFreshnessPolicy(
            Duration.ofSeconds(15), Duration.ofSeconds(5)
    );

    @Test
    void shouldAcceptFreshTimestampWithinTolerance() {
        Instant now = Instant.parse("2026-11-02T12:00:00Z");

        assertThat(policy.isAcceptable(now.minusSeconds(10), now)).isTrue();
        assertThat(policy.isAcceptable(now.plusSeconds(3), now)).isTrue();
    }

    @Test
    void shouldRejectStaleAndFutureTimestamps() {
        Instant now = Instant.parse("2026-11-02T12:00:00Z");

        assertThat(policy.isAcceptable(now.minusSeconds(16), now)).isFalse();
        assertThat(policy.isAcceptable(now.plusSeconds(6), now)).isFalse();
    }
}
