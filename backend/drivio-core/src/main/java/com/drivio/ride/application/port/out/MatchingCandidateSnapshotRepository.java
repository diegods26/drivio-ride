package com.drivio.ride.application.port.out;

import java.util.List;
import java.util.UUID;

/** Durable, immutable proximity-ordered candidate list captured for one matching round. */
public interface MatchingCandidateSnapshotRepository {

    boolean exists(UUID matchingRoundId);

    /** Creates the snapshot once. A concurrent or repeated initialization leaves the first snapshot unchanged. */
    boolean createIfAbsent(UUID matchingRoundId, List<UUID> orderedDriverIds);

    /** Reads a stable page from the persisted proximity order. */
    List<UUID> findPage(UUID matchingRoundId, int offset, int limit);
}
