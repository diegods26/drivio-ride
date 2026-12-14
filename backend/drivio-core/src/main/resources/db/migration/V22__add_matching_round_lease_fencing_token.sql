ALTER TABLE matching_rounds
    ADD COLUMN processing_lease_fencing_token BIGINT NOT NULL DEFAULT 0;

ALTER TABLE matching_rounds
    ADD CONSTRAINT ck_matching_round_lease_fencing_token_non_negative
    CHECK (processing_lease_fencing_token >= 0);
