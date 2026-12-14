# Administration and Audit Trail

## Scope

Phase 10 adds a private append-only audit trail for administrative operations.
All `/api/v1/admin/**` endpoints remain restricted to active users with the
`ADMIN` role.

## Audit events

Each event records:

- administrator actor ID;
- administrative action;
- target type and target ID;
- success or failure outcome;
- optional sanitized metadata;
- UTC occurrence timestamp.

Failure metadata is required. Success metadata is optional. Audit events cannot
be updated or deleted through the application API.

## Existing admin operations

The following operations emit success events:

- manual or final driver license review;
- final driver approval;
- vehicle approval.

## API

- `GET /api/v1/admin/audit` lists up to 100 recent audit events.
- `POST /api/v1/admin/drivers/{driverId}/approval`
- `POST /api/v1/admin/drivers/{driverId}/license-review`
- `POST /api/v1/admin/drivers/vehicles/{vehicleId}/approval`

## Persistence

Flyway migration V8 creates `administration_audit_events` with foreign keys to
users and indexes for event time, administrator, and target history. Database
constraints enforce supported actions, target types and outcomes.
