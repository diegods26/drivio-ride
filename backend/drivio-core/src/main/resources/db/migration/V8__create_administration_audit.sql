CREATE TABLE administration_audit_events (
    id UUID PRIMARY KEY,
    actor_id UUID NOT NULL,
    action VARCHAR(40) NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id UUID NOT NULL,
    outcome VARCHAR(10) NOT NULL,
    metadata VARCHAR(1000),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_administration_audit_actor FOREIGN KEY (actor_id) REFERENCES users (id),
    CONSTRAINT ck_administration_audit_action CHECK (action IN (
        'DRIVER_LICENSE_REVIEWED', 'DRIVER_APPROVED', 'DRIVER_SUSPENDED',
        'DRIVER_VEHICLE_APPROVED', 'RIDE_ADMIN_CANCELLED'
    )),
    CONSTRAINT ck_administration_audit_target CHECK (target_type IN (
        'DRIVER_PROFILE', 'DRIVER_LICENSE', 'DRIVER_VEHICLE', 'RIDE'
    )),
    CONSTRAINT ck_administration_audit_outcome CHECK (outcome IN ('SUCCESS', 'FAILURE')),
    CONSTRAINT ck_administration_audit_failure_metadata CHECK (
        outcome = 'SUCCESS' OR metadata IS NOT NULL
    )
);

CREATE INDEX ix_administration_audit_occurred
    ON administration_audit_events (occurred_at DESC);
CREATE INDEX ix_administration_audit_actor
    ON administration_audit_events (actor_id, occurred_at DESC);
CREATE INDEX ix_administration_audit_target
    ON administration_audit_events (target_type, target_id, occurred_at DESC);
