CREATE TABLE matching_rounds (
    id UUID PRIMARY KEY,
    ride_id UUID NOT NULL,
    round_number INTEGER NOT NULL,
    category VARCHAR(20) NOT NULL,
    search_radius_km NUMERIC(4, 1) NOT NULL,
    platform_commission_percent NUMERIC(5, 2) NOT NULL,
    reason VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_matching_rounds_ride
        FOREIGN KEY (ride_id) REFERENCES rides (id),
    CONSTRAINT uk_matching_rounds_ride_number
        UNIQUE (ride_id, round_number),
    CONSTRAINT uk_matching_rounds_id_ride
        UNIQUE (id, ride_id),
    CONSTRAINT ck_matching_rounds_number
        CHECK (round_number > 0),
    CONSTRAINT ck_matching_rounds_category
        CHECK (category IN ('STANDARD', 'COMFORT', 'PREMIUM')),
    CONSTRAINT ck_matching_rounds_radius
        CHECK (search_radius_km IN (5.0, 10.0, 15.0)),
    CONSTRAINT ck_matching_rounds_commission
        CHECK (platform_commission_percent IN (20.00, 25.00, 30.00)),
    CONSTRAINT ck_matching_rounds_premium_adjustments
        CHECK (
            category = 'PREMIUM'
            OR (search_radius_km = 5.0 AND platform_commission_percent = 30.00)
        ),
    CONSTRAINT ck_matching_rounds_reason
        CHECK (reason IN ('INITIAL', 'SEARCH_RADIUS_EXPANSION', 'COMMISSION_REDUCTION')),
    CONSTRAINT ck_matching_rounds_adjustment_category
        CHECK (reason = 'INITIAL' OR category = 'PREMIUM'),
    CONSTRAINT ck_matching_rounds_status
        CHECK (status IN ('OPEN', 'EXHAUSTED', 'ACCEPTED', 'CANCELLED')),
    CONSTRAINT ck_matching_rounds_completion
        CHECK (
            (status = 'OPEN' AND completed_at IS NULL)
            OR (status <> 'OPEN' AND completed_at IS NOT NULL)
        ),
    CONSTRAINT ck_matching_rounds_completion_time
        CHECK (completed_at IS NULL OR completed_at >= created_at)
);

CREATE UNIQUE INDEX uk_matching_rounds_one_open_per_ride
    ON matching_rounds (ride_id)
    WHERE status = 'OPEN';

CREATE INDEX ix_matching_rounds_ride_number
    ON matching_rounds (ride_id, round_number DESC);

-- Historical attempts remain valid without a round association. Every new attempt
-- is created through the domain factory with a non-null matchingRoundId.
ALTER TABLE ride_offer_attempts
    ADD COLUMN matching_round_id UUID;

ALTER TABLE ride_offer_attempts
    DROP CONSTRAINT uk_ride_offer_attempts_ride_driver;

ALTER TABLE ride_offer_attempts
    ADD CONSTRAINT fk_ride_offer_attempts_matching_round
    FOREIGN KEY (matching_round_id, ride_id)
    REFERENCES matching_rounds (id, ride_id);

CREATE UNIQUE INDEX uk_ride_offer_attempts_round_driver
    ON ride_offer_attempts (matching_round_id, driver_id)
    WHERE matching_round_id IS NOT NULL;

CREATE INDEX ix_ride_offer_attempts_round_created
    ON ride_offer_attempts (matching_round_id, created_at)
    WHERE matching_round_id IS NOT NULL;
