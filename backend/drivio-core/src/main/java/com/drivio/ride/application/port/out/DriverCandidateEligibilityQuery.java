package com.drivio.ride.application.port.out;

import com.drivio.ride.domain.model.RideCategory;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Batch read model for matching eligibility; returned IDs are not distance-ordered. */
public interface DriverCandidateEligibilityQuery {
    Set<UUID> findEligibleDriverIds(List<UUID> candidateDriverIds, RideCategory category);
}
