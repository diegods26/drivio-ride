package com.drivio.administration.infrastructure.persistence.jpa;

import com.drivio.administration.infrastructure.persistence.jpa.entity.AdministrationAuditJpaEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AdministrationAuditJpaRepository extends JpaRepository<AdministrationAuditJpaEntity, UUID> {
    List<AdministrationAuditJpaEntity> findAllByOrderByOccurredAtDesc(Pageable pageable);
}
