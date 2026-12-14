package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.infrastructure.persistence.jpa.entity.RideJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RideJpaRepository extends JpaRepository<RideJpaEntity, UUID> {

    Optional<RideJpaEntity> findFirstByPassengerIdAndStatusInOrderByCreatedAtDesc(
            UUID passengerId,
            Collection<RideStatus> statuses
    );

    Optional<RideJpaEntity> findFirstByDriverIdAndStatusInOrderByCreatedAtDesc(
            UUID driverId,
            Collection<RideStatus> statuses
    );

    List<RideJpaEntity> findByPassengerIdOrderByCreatedAtDesc(UUID passengerId);

    List<RideJpaEntity> findByDriverIdOrderByCreatedAtDesc(UUID driverId);
}
