package com.drivio.ride.application.dto;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Server-authoritative delivery timestamp and deadline returned to the driver app. */
public record OfferDeliveryAcknowledgementResult(
        UUID offerAttemptId,
        Instant deliveredAt,
        Instant expiresAt
) {
    public OfferDeliveryAcknowledgementResult {
        Objects.requireNonNull(offerAttemptId, "Offer attempt id is required");
        Objects.requireNonNull(deliveredAt, "Delivery time is required");
        Objects.requireNonNull(expiresAt, "Expiration time is required");
        if (!expiresAt.isAfter(deliveredAt)) {
            throw new IllegalArgumentException("Expiration must be after delivery");
        }
    }
}
