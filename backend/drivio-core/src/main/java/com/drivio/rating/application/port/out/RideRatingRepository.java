package com.drivio.rating.application.port.out;

import com.drivio.rating.domain.RideRating;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RideRatingRepository {
    Optional<RideRating> findByRideIdAndAuthorId(UUID rideId, UUID authorId);
    List<RideRating> findByTargetId(UUID targetId);
    RideRating save(RideRating rating);
}
