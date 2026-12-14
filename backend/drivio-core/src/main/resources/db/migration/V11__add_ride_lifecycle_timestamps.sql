ALTER TABLE rides
    ADD COLUMN driver_arrived_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN started_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN completed_at TIMESTAMP WITH TIME ZONE;

-- Existing rows cannot reveal their historical event instants. For legacy active/completed
-- rides, use updated_at as a conservative placeholder rather than inventing elapsed time.
UPDATE rides
SET driver_arrived_at = updated_at
WHERE status IN ('DRIVER_ARRIVED', 'IN_PROGRESS', 'COMPLETED');

UPDATE rides
SET started_at = updated_at
WHERE status IN ('IN_PROGRESS', 'COMPLETED');

UPDATE rides
SET completed_at = updated_at
WHERE status = 'COMPLETED';

ALTER TABLE rides
    ADD CONSTRAINT ck_rides_arrived_state_has_timestamp
        CHECK (status NOT IN ('DRIVER_ARRIVED', 'IN_PROGRESS', 'COMPLETED') OR driver_arrived_at IS NOT NULL),
    ADD CONSTRAINT ck_rides_started_state_has_timestamp
        CHECK (status NOT IN ('IN_PROGRESS', 'COMPLETED') OR started_at IS NOT NULL),
    ADD CONSTRAINT ck_rides_completed_state_has_timestamp
        CHECK (status <> 'COMPLETED' OR completed_at IS NOT NULL),
    ADD CONSTRAINT ck_rides_lifecycle_timestamps_order
        CHECK (
            (driver_arrived_at IS NULL OR driver_arrived_at >= created_at)
            AND (started_at IS NULL OR (driver_arrived_at IS NOT NULL AND started_at >= driver_arrived_at))
            AND (completed_at IS NULL OR (started_at IS NOT NULL AND completed_at >= started_at))
        );
