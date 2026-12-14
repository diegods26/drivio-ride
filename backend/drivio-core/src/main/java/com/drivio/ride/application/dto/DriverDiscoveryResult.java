package com.drivio.ride.application.dto;

import java.util.List;
import java.util.UUID;

/** One proximity-ordered candidate-snapshot page plus the durable cursor from which it was read. */
public record DriverDiscoveryResult(
        List<UUID> eligibleDriverIds,
        int scannedCandidateCount,
        boolean moreNearbyCandidatesAvailable,
        int scanOffset
) {
    public DriverDiscoveryResult {
        eligibleDriverIds = List.copyOf(eligibleDriverIds);
        if (scannedCandidateCount < 0) throw new IllegalArgumentException("Scanned candidate count cannot be negative");
        if (scanOffset < 0) throw new IllegalArgumentException("Scan offset cannot be negative");
    }

    public DriverDiscoveryResult(List<UUID> eligibleDriverIds, int scannedCandidateCount,
                                 boolean moreNearbyCandidatesAvailable) {
        this(eligibleDriverIds, scannedCandidateCount, moreNearbyCandidatesAvailable, 0);
    }
}
