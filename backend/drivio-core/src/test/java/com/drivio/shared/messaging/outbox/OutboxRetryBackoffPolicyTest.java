package com.drivio.shared.infrastructure.messaging.outbox;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxRetryBackoffPolicyTest {
    private final OutboxRetryBackoffPolicy policy = new OutboxRetryBackoffPolicy(Duration.ofMinutes(5));

    @Test
    void shouldIncreaseRetryDelayExponentially() {
        assertThat(policy.delayForAttempt(0)).isEqualTo(Duration.ofSeconds(1));
        assertThat(policy.delayForAttempt(1)).isEqualTo(Duration.ofSeconds(2));
        assertThat(policy.delayForAttempt(2)).isEqualTo(Duration.ofSeconds(4));
        assertThat(policy.delayForAttempt(3)).isEqualTo(Duration.ofSeconds(8));
    }

    @Test
    void shouldCapRetryDelayAtConfiguredMaximum() {
        assertThat(policy.delayForAttempt(10)).isEqualTo(Duration.ofMinutes(5));
    }

    @Test
    void shouldRejectNegativeAttemptCount() {
        assertThatThrownBy(() -> policy.delayForAttempt(-1)).isInstanceOf(IllegalArgumentException.class);
    }
}
