package com.drivio.rating.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record RideRating(
        UUID id,
        UUID rideId,
        UUID authorId,
        UUID targetId,
        RatingActor actor,
        int score,
        String comment,
        Instant createdAt
) {

    public RideRating {
        Objects.requireNonNull(id, "Rating id is required");
        Objects.requireNonNull(rideId, "Ride id is required");
        Objects.requireNonNull(authorId, "Author id is required");
        Objects.requireNonNull(targetId, "Target id is required");
        Objects.requireNonNull(actor, "Rating actor is required");
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("Rating score must be between 1 and 5");
        }
        comment = normalizeComment(comment);
        Objects.requireNonNull(createdAt, "Rating creation time is required");
    }

    public static RideRating create(
            UUID rideId, UUID authorId, UUID targetId,
            RatingActor actor, int score, String comment
    ) {
        Objects.requireNonNull(actor, "Rating actor is required");
        return new RideRating(
                UUID.randomUUID(), rideId, authorId, targetId,
                actor, score, comment, Instant.now()
        );
    }

    private static String normalizeComment(String value) {
        if (value == null) return null;
        String normalized = value.trim();
        if (normalized.isEmpty()) return null;
        if (normalized.length() > 500) {
            throw new IllegalArgumentException("Rating comment is invalid");
        }
        return normalized;
    }
}
