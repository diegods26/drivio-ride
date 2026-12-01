CREATE TABLE rides (
    id UUID PRIMARY KEY,
    passenger_id UUID NOT NULL,
    driver_id UUID,
    status VARCHAR(30) NOT NULL,
    origin_latitude DOUBLE PRECISION NOT NULL,
    origin_longitude DOUBLE PRECISION NOT NULL,
    destination_latitude DOUBLE PRECISION NOT NULL,
    destination_longitude DOUBLE PRECISION NOT NULL,
    estimated_fare NUMERIC(12, 2) NOT NULL,
    estimated_distance_km NUMERIC(10, 3) NOT NULL,
    fare_estimation_method VARCHAR(40) NOT NULL,
    currency CHAR(3) NOT NULL,
    actual_fare NUMERIC(12, 2),
    cancellation_reason VARCHAR(200),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_rides_passenger
        FOREIGN KEY (passenger_id) REFERENCES users (id),
    CONSTRAINT fk_rides_driver
        FOREIGN KEY (driver_id) REFERENCES users (id),
    CONSTRAINT ck_rides_status
        CHECK (status IN (
            'REQUESTED', 'MATCHING', 'ACCEPTED', 'DRIVER_ARRIVED',
            'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'EXPIRED', 'FAILED'
        )),
    CONSTRAINT ck_rides_origin_latitude CHECK (origin_latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_rides_origin_longitude CHECK (origin_longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_rides_destination_latitude CHECK (destination_latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_rides_destination_longitude CHECK (destination_longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_rides_estimated_fare CHECK (estimated_fare >= 0),
    CONSTRAINT ck_rides_actual_fare CHECK (actual_fare IS NULL OR actual_fare >= 0),
    CONSTRAINT ck_rides_completed_has_fare
        CHECK (status <> 'COMPLETED' OR actual_fare IS NOT NULL),
    CONSTRAINT ck_rides_cancelled_has_reason
        CHECK (status <> 'CANCELLED' OR cancellation_reason IS NOT NULL),
    CONSTRAINT ck_rides_assigned_status_has_driver
        CHECK (
            status NOT IN ('ACCEPTED', 'DRIVER_ARRIVED', 'IN_PROGRESS', 'COMPLETED')
            OR driver_id IS NOT NULL
        )
);

CREATE UNIQUE INDEX uk_rides_one_active_per_passenger
    ON rides (passenger_id)
    WHERE status IN ('REQUESTED', 'MATCHING', 'ACCEPTED', 'DRIVER_ARRIVED', 'IN_PROGRESS');

CREATE UNIQUE INDEX uk_rides_one_active_per_driver
    ON rides (driver_id)
    WHERE driver_id IS NOT NULL
      AND status IN ('ACCEPTED', 'DRIVER_ARRIVED', 'IN_PROGRESS');

CREATE INDEX ix_rides_passenger_history
    ON rides (passenger_id, created_at DESC);

CREATE INDEX ix_rides_driver_history
    ON rides (driver_id, created_at DESC);