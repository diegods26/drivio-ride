ALTER TABLE matching_rounds
    ADD COLUMN processing_lease_owner UUID,
    ADD COLUMN processing_lease_until TIMESTAMPTZ;

ALTER TABLE matching_rounds
    ADD CONSTRAINT ck_matching_round_processing_lease_pair
    CHECK ((processing_lease_owner IS NULL AND processing_lease_until IS NULL)
        OR (processing_lease_owner IS NOT NULL AND processing_lease_until IS NOT NULL));

CREATE INDEX ix_matching_rounds_expired_processing_leases
    ON matching_rounds (processing_lease_until)
    WHERE status = 'OPEN' AND processing_lease_owner IS NOT NULL;
