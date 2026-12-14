package com.drivio.rating.application.dto;

import com.drivio.rating.domain.RatingActor;

import java.time.Instant;
import java.util.UUID;

public record RideRatingView(
        UUID id, UUID rideId, UUID authorId, UUID targetId,
        RatingActor actor, int score, String comment, Instant createdAt
) {
}
