package com.drivio.rating.infrastructure.persistence.jpa;

import com.drivio.rating.application.port.out.RideRatingRepository;
import com.drivio.rating.domain.RideRating;
import com.drivio.rating.infrastructure.persistence.jpa.entity.RideRatingJpaEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RideRatingJpaAdapter implements RideRatingRepository {
    private final RideRatingJpaRepository repository;

    public RideRatingJpaAdapter(RideRatingJpaRepository repository) { this.repository=repository; }

    @Override
    public Optional<RideRating> findByRideIdAndAuthorId(UUID rideId, UUID authorId) {
        return repository.findByRideIdAndAuthorId(rideId, authorId).map(this::restore);
    }

    @Override
    public List<RideRating> findByTargetId(UUID targetId) {
        return repository.findByTargetIdOrderByCreatedAtDesc(targetId).stream().map(this::restore).toList();
    }

    @Override
    public RideRating save(RideRating rating) {
        repository.save(new RideRatingJpaEntity(rating.id(), rating.rideId(), rating.authorId(),
                rating.targetId(), rating.actor(), rating.score(), rating.comment(), rating.createdAt()));
        return rating;
    }

    private RideRating restore(RideRatingJpaEntity entity) {
        return new RideRating(entity.getId(), entity.getRideId(), entity.getAuthorId(), entity.getTargetId(),
                entity.getActor(), entity.getScore(), entity.getComment(), entity.getCreatedAt());
    }
}
