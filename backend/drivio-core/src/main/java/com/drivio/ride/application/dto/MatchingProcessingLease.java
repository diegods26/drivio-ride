package com.drivio.ride.application.dto;

import java.util.UUID;

/** Fencing identity for one ownership period of a matching round. */
public record MatchingProcessingLease(UUID roundId, UUID ownerId, long fencingToken) {
    public MatchingProcessingLease {
        if (roundId == null || ownerId == null) {
            throw new IllegalArgumentException("Lease round and owner are required");
        }
        if (fencingToken < 1) {
            throw new IllegalArgumentException("Lease fencing token must be positive");
        }
    }
}
