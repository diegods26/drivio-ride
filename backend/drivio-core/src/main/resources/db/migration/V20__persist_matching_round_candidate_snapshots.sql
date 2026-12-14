-- Existing OPEN rounds used offsets against a mutable GEO index. Rewind them before
-- creating the first durable snapshot; prior offer attempts remain excluded by the application query.
UPDATE matching_rounds
   SET candidate_scan_offset = 0
 WHERE status = 'OPEN';

CREATE TABLE matching_round_candidate_snapshots (
    matching_round_id UUID PRIMARY KEY,
    candidate_count INTEGER NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_matching_candidate_snapshots_round
        FOREIGN KEY (matching_round_id) REFERENCES matching_rounds (id) ON DELETE CASCADE,
    CONSTRAINT ck_matching_candidate_snapshots_count
        CHECK (candidate_count >= 0)
);

-- No FK to users: the GEO index can contain stale IDs, which the eligibility query filters out.
CREATE TABLE matching_round_candidates (
    matching_round_id UUID NOT NULL,
    candidate_position INTEGER NOT NULL,
    driver_id UUID NOT NULL,
    CONSTRAINT pk_matching_round_candidates
        PRIMARY KEY (matching_round_id, candidate_position),
    CONSTRAINT uk_matching_round_candidates_driver
        UNIQUE (matching_round_id, driver_id),
    CONSTRAINT fk_matching_round_candidates_snapshot
        FOREIGN KEY (matching_round_id)
        REFERENCES matching_round_candidate_snapshots (matching_round_id) ON DELETE CASCADE,
    CONSTRAINT ck_matching_round_candidates_position
        CHECK (candidate_position >= 0)
);

