package com.drivio.administration.infrastructure.persistence;

import com.drivio.administration.application.port.out.AuditEventRepository;
import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditEvent;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.infrastructure.persistence.jpa.UserJpaRepository;
import com.drivio.iam.infrastructure.persistence.jpa.entity.UserJpaEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AdministrationAuditJpaIntegrationTest {

    @Autowired private AuditEventRepository repository;
    @Autowired private UserJpaRepository userRepository;

    @Test
    void shouldPersistAndRestoreAdministrativeAuditEvent() {
        UUID actorId = createAdmin();
        UUID targetId = UUID.randomUUID();
        AuditEvent event = AuditEvent.create(
                actorId, AuditAction.DRIVER_APPROVED,
                AuditTargetType.DRIVER_PROFILE, targetId,
                AuditOutcome.SUCCESS, "driver approval completed"
        );

        repository.save(event);

        assertThat(repository.findRecent(100)).hasSize(1);
        assertThat(repository.findRecent(100).getFirst().targetId()).isEqualTo(targetId);
    }

    private UUID createAdmin() {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        String cpf = String.format("%011d", Math.floorMod(id.hashCode(), 1_00000000000L));
        userRepository.save(new UserJpaEntity(
                id, "Audit Admin", "audit-" + id + "@example.com", cpf,
                "encoded-password", Role.ADMIN, true, now, now
        ));
        return id;
    }
}
