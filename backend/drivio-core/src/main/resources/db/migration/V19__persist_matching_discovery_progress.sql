ALTER TABLE matching_rounds
    ADD COLUMN candidate_scan_offset INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_matching_rounds_candidate_scan_offset CHECK (candidate_scan_offset >= 0);

CREATE INDEX ix_matching_rounds_open_recovery
    ON matching_rounds (created_at ASC)
    WHERE status = 'OPEN';

CREATE INDEX ix_ride_offer_attempts_round_pending
    ON ride_offer_attempts (matching_round_id)
    WHERE status = 'PENDING' AND matching_round_id IS NOT NULL;
