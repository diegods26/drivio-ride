# Driver Matching

## Scope

Phase 7 adds explicit Redis offers for ride matching. A passenger request is
persisted as `REQUESTED`, moved to `MATCHING`, and evaluated against fresh driver
locations. The matching algorithm does not assign arbitrary drivers directly.

## Eligibility

A candidate must:

- be approved by an administrator;
- have a currently valid verified license;
- be online;
- have an active and approved vehicle;
- have a fresh location in the Redis GEO index within 5 km of the ride origin.

Candidates are evaluated in proximity order. The first eligible candidate receives
an explicit offer; if no eligible candidate exists, the ride remains `MATCHING`
without an assigned driver.

## Redis offer lifecycle

An offer expires after 30 seconds and is represented by:

- a ride-and-driver offer key;
- the ride's outstanding-driver key;
- a per-driver set of outstanding ride IDs.

The offer creation and revocation operations use Redis Lua scripts so that offer
assignment and removal are atomic. Driver acceptance requires the live Redis
offer to belong to the authenticated driver, not only an assigned `driverId` in
PostgreSQL.

## API

- `GET /api/v1/rides/offers` lists live offers for the authenticated driver.
- `PUT /api/v1/rides/{rideId}/acceptance` accepts only a live offer for that
  driver.

Accepted offers are revoked immediately. Expired offers cannot be accepted,
even when the ride row still retains the assigned driver before a retry or
expiration cleanup.

## Concurrency boundaries

JPA optimistic locking remains the persistence guard for lifecycle transitions.
Redis is the ephemeral offer truth; PostgreSQL retains the ride and its
assignment snapshot. Redis outage must not manufacture an offer or permit
acceptance.
