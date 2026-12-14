ALTER TABLE outbox_messages
    ADD COLUMN locked_until TIMESTAMP WITH TIME ZONE,
    ADD COLUMN locked_by UUID;

ALTER TABLE outbox_messages
    ADD CONSTRAINT ck_outbox_lease_pair CHECK (
        (locked_until IS NULL AND locked_by IS NULL)
        OR (locked_until IS NOT NULL AND locked_by IS NOT NULL)
    );

ALTER TABLE outbox_messages
    ADD CONSTRAINT ck_outbox_published_unlocked CHECK (
        status <> 'PUBLISHED' OR (locked_until IS NULL AND locked_by IS NULL)
    );

CREATE INDEX ix_outbox_claimable
    ON outbox_messages (next_attempt_at, occurred_at, locked_until)
    WHERE status = 'PENDING';
