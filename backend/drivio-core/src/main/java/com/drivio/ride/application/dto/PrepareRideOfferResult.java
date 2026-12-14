package com.drivio.ride.application.dto;

import java.util.Optional;
import java.util.UUID;

/** Outcome of preparing at most one sequential driver offer. */
public record PrepareRideOfferResult(
        Optional<UUID> offerAttemptId,
        int scannedCandidateCount,
        boolean moreNearbyCandidatesAvailable
) {
    public PrepareRideOfferResult {
        offerAttemptId = offerAttemptId == null ? Optional.empty() : offerAttemptId;
        if (scannedCandidateCount < 0) {
            throw new IllegalArgumentException("Scanned candidate count cannot be negative");
        }
    }
}
