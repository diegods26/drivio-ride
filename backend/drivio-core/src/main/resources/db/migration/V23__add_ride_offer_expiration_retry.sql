
ALTER TABLE ride_offer_attempts
    ADD COLUMN expiration_retry_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_ride_offer_attempts_due_expiration
    ON ride_offer_attempts (expires_at, id)
    WHERE status = 'PENDING'
      AND delivered_at IS NOT NULL;

CREATE INDEX idx_ride_offer_attempts_expiration_retry
    ON ride_offer_attempts (expiration_retry_at, id)
    WHERE status = 'PENDING'
      AND delivered_at IS NOT NULL
      AND expiration_retry_at IS NOT NULL;
