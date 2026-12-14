package com.drivio.administration.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditEventTest {

    @Test
    void shouldCreateAppendOnlyAdminAuditEvent() {
        AuditEvent event = AuditEvent.create(
                UUID.randomUUID(), AuditAction.DRIVER_APPROVED,
                AuditTargetType.DRIVER_PROFILE, UUID.randomUUID(),
                AuditOutcome.SUCCESS, "license and vehicle verified"
        );

        assertThat(event.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(event.actorId()).isNotNull();
        assertThat(event.occurredAt()).isNotNull();
    }

    @Test
    void shouldRejectBlankActionMetadata() {
        assertThatThrownBy(() -> AuditEvent.create(
                UUID.randomUUID(), AuditAction.DRIVER_APPROVED,
                AuditTargetType.DRIVER_PROFILE, UUID.randomUUID(),
                AuditOutcome.FAILURE, "  "
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("metadata");
    }
}
