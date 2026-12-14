package com.drivio.shared.infrastructure.persistence.jpa;

import com.drivio.shared.infrastructure.persistence.jpa.entity.OutboxMessageJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;


public interface OutboxMessageJpaRepository extends JpaRepository<OutboxMessageJpaEntity, java.util.UUID> {
}
