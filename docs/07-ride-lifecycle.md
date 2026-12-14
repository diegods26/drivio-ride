# Ride Lifecycle

## Scope

The ride module owns request, matching state, acceptance, arrival, start,
completion, passenger/driver cancellation, expiration and failure. A ride is
addressed by an aggregate root and every transition is validated in Java domain
code before persistence.

## Lifecycle

```text
REQUESTED -> MATCHING -> ACCEPTED -> DRIVER_ARRIVED -> IN_PROGRESS -> COMPLETED

REQUESTED/MATCHING/ACCEPTED/DRIVER_ARRIVED -> CANCELLED
REQUESTED/MATCHING -> EXPIRED
Any non-terminal state -> FAILED
```

Terminal states cannot transition again. Completed rides require a final fare.
Cancelled rides require a reason. Passenger cancellation is limited to states
before trip start; driver cancellation is limited to accepted or arrived states.

## REST surface

- `POST /api/v1/rides` creates a ride for the authenticated passenger.
- `GET /api/v1/rides/{rideId}` returns it only to a participant.
- `GET /api/v1/rides` returns the authenticated participant history.
- `PUT /api/v1/rides/{rideId}/cancellation` cancels according to the actor and lifecycle state.
- `PUT /api/v1/rides/{rideId}/acceptance` is driver-only and accepts an already assigned offer.
- `PUT /api/v1/rides/{rideId}/arrival` marks the assigned driver's arrival.
- `PUT /api/v1/rides/{rideId}/start` starts the trip after arrival.
- `PUT /api/v1/rides/{rideId}/completion` completes it with a validated BRL final fare.
- `GET /api/v1/rides/{rideId}/location` returns the Redis snapshot only to the passenger owner or assigned driver during an active trackable state.

## Identity and authorization

The authenticated actor is resolved against PostgreSQL and its server-controlled
role. The request payload never accepts a passenger or ride participant ID.
Reading or cancelling a ride requires membership as passenger owner or assigned
driver. Administrator cancellation is not an implicit participant action.

## Matching boundary

Phase 6 does not implement the matching algorithm or create offers. A driver
can accept only a ride that has an outstanding `driverId` assigned to that exact
driver. Matching will generate and revoke offers in a later phase. This prevents
a client from accepting an arbitrary ride ID.

## Tracking authorization

The ride location endpoint remains tied to an active ride relationship:

- Status must be `ACCEPTED`, `DRIVER_ARRIVED`, or `IN_PROGRESS`.
- Actor must be the passenger owner or the assigned driver.
- Location is read from the short-lived Redis snapshot.
- No ride-wide position endpoint is public to third parties or admins.
- Tracking stops automatically at terminal ride states and lease expiry.

## Persistence

PostgreSQL stores the ride, fare estimate snapshot, route, status, participant
IDs, cancellation reason, timestamps and optimistic-lock version. Partial unique
indexes allow only one active ride per passenger and one active ride per driver.

The ride update is versioned; stale concurrent transitions should fail rather
than overwrite a newer ride state. Redis remains an ephemeral location cache,
not a source of ride history or payment truth.

## Explicit non-goals

Payment occurs in a later phase and is never charged by the ride aggregate.
Ratings, notification fan-out, dynamic pricing, shared rides and real map
routing are also outside this implementation stage.
