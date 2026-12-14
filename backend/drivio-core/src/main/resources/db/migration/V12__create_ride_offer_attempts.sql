CREATE TABLE ride_offer_attempts (
    id UUID PRIMARY KEY,
    ride_id UUID NOT NULL,
    driver_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    driver_latitude DOUBLE PRECISION NOT NULL,
    driver_longitude DOUBLE PRECISION NOT NULL,
    pickup_latitude DOUBLE PRECISION NOT NULL,
    pickup_longitude DOUBLE PRECISION NOT NULL,
    destination_latitude DOUBLE PRECISION NOT NULL,
    destination_longitude DOUBLE PRECISION NOT NULL,
    approach_distance_meters DOUBLE PRECISION NOT NULL,
    approach_duration_seconds DOUBLE PRECISION NOT NULL,
    approach_geometry TEXT NOT NULL,
    trip_distance_meters DOUBLE PRECISION NOT NULL,
    trip_duration_seconds DOUBLE PRECISION NOT NULL,
    trip_geometry TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    responded_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_ride_offer_attempts_ride FOREIGN KEY (ride_id) REFERENCES rides (id),
    CONSTRAINT fk_ride_offer_attempts_driver FOREIGN KEY (driver_id) REFERENCES users (id),
    CONSTRAINT uk_ride_offer_attempts_ride_driver UNIQUE (ride_id, driver_id),
    CONSTRAINT ck_ride_offer_attempts_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT ck_ride_offer_attempts_expiration CHECK (expires_at = created_at + INTERVAL '10 seconds'),
    CONSTRAINT ck_ride_offer_attempts_response CHECK (
        (status = 'PENDING' AND responded_at IS NULL)
        OR (status <> 'PENDING' AND responded_at IS NOT NULL)
    ),
    CONSTRAINT ck_ride_offer_attempts_response_time CHECK (
        responded_at IS NULL OR (responded_at >= created_at
            AND (status <> 'ACCEPTED' OR responded_at < expires_at)
            AND (status <> 'EXPIRED' OR responded_at >= expires_at))
    ),
    CONSTRAINT ck_ride_offer_attempts_nonnegative_routes CHECK (
        approach_distance_meters >= 0 AND approach_duration_seconds >= 0
        AND trip_distance_meters >= 0 AND trip_duration_seconds >= 0
    ),
    CONSTRAINT ck_ride_offer_attempts_coordinates CHECK (
        driver_latitude BETWEEN -90 AND 90 AND driver_longitude BETWEEN -180 AND 180
        AND pickup_latitude BETWEEN -90 AND 90 AND pickup_longitude BETWEEN -180 AND 180
        AND destination_latitude BETWEEN -90 AND 90 AND destination_longitude BETWEEN -180 AND 180
    )
);

CREATE INDEX ix_ride_offer_attempts_ride_created
    ON ride_offer_attempts (ride_id, created_at);
CREATE UNIQUE INDEX uk_ride_offer_attempts_one_pending_per_ride
    ON ride_offer_attempts (ride_id)
    WHERE status = 'PENDING';

CREATE INDEX ix_ride_offer_attempts_pending_expiration
    ON ride_offer_attempts (expires_at)
    WHERE status = 'PENDING';
CREATE INDEX ix_ride_offer_attempts_driver_created
    ON ride_offer_attempts (driver_id, created_at DESC);
