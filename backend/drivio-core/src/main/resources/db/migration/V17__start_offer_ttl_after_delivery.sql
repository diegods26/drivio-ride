-- Existing offers used creation time as their delivery time; preserve their historical deadlines.
ALTER TABLE ride_offer_attempts
    ADD COLUMN delivered_at TIMESTAMP WITH TIME ZONE;

UPDATE ride_offer_attempts
SET delivered_at = created_at
WHERE expires_at IS NOT NULL;

ALTER TABLE ride_offer_attempts
    ALTER COLUMN expires_at DROP NOT NULL;

ALTER TABLE ride_offer_attempts
    DROP CONSTRAINT ck_ride_offer_attempts_expiration;

ALTER TABLE ride_offer_attempts
    ADD CONSTRAINT ck_ride_offer_attempts_delivery_window
    CHECK (
        (delivered_at IS NULL AND expires_at IS NULL)
        OR (delivered_at IS NOT NULL AND expires_at = delivered_at + INTERVAL '10 seconds')
    );

ALTER TABLE ride_offer_attempts
    ADD CONSTRAINT ck_ride_offer_attempts_delivery_time
    CHECK (delivered_at IS NULL OR delivered_at >= created_at);

ALTER TABLE ride_offer_attempts
    DROP CONSTRAINT ck_ride_offer_attempts_response_time;

ALTER TABLE ride_offer_attempts
    ADD CONSTRAINT ck_ride_offer_attempts_response_time CHECK (
        responded_at IS NULL OR (
            responded_at >= created_at
            AND (delivered_at IS NULL OR responded_at >= delivered_at)
            AND (status <> 'ACCEPTED' OR (expires_at IS NOT NULL AND responded_at < expires_at))
            AND (status <> 'DECLINED' OR (expires_at IS NOT NULL AND responded_at < expires_at))
            AND (status <> 'EXPIRED' OR (expires_at IS NOT NULL AND responded_at >= expires_at))
        )
    );

CREATE INDEX ix_ride_offer_attempts_pending_undelivered
    ON ride_offer_attempts (created_at)
    WHERE status = 'PENDING' AND delivered_at IS NULL;
