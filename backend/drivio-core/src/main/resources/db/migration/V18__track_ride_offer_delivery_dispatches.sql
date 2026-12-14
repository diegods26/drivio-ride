-- Durable retry metadata for offers that have not yet been acknowledged by a driver device.
ALTER TABLE ride_offer_attempts
    ADD COLUMN last_dispatch_attempt_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN dispatch_attempt_count INTEGER NOT NULL DEFAULT 0;

ALTER TABLE ride_offer_attempts
    ADD CONSTRAINT ck_ride_offer_attempts_dispatch_count
    CHECK (dispatch_attempt_count >= 0);

DROP INDEX IF EXISTS ix_ride_offer_attempts_pending_undelivered;

CREATE INDEX ix_ride_offer_attempts_undelivered_dispatch
    ON ride_offer_attempts (last_dispatch_attempt_at, created_at)
    WHERE status = 'PENDING' AND delivered_at IS NULL;
