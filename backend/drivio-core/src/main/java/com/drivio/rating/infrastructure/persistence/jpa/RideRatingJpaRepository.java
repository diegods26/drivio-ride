package com.drivio.rating.infrastructure.persistence.jpa;

import com.drivio.rating.infrastructure.persistence.jpa.entity.RideRatingJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RideRatingJpaRepository extends JpaRepository<RideRatingJpaEntity, UUID> {
    Optional<RideRatingJpaEntity> findByRideIdAndAuthorId(UUID rideId, UUID authorId);
    List<RideRatingJpaEntity> findByTargetIdOrderByCreatedAtDesc(UUID targetId);
}
