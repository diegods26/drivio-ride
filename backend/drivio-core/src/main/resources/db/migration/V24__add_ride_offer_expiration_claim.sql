
ALTER TABLE ride_offer_attempts
    ADD COLUMN expiration_claimed_until TIMESTAMP WITH TIME ZONE,
    ADD COLUMN expiration_claim_token UUID;
