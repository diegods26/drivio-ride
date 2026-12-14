# Driver Location: Security and Operations

## Scope implemented in Phase 5

The location slice accepts updates from an authenticated driver over STOMP,
validates coordinates and timestamps, checks that the account is an active
`DRIVER` whose profile is approved, online, has an active vehicle, and has a
currently valid license, applies a distributed rate limit, and stores the latest
position temporarily in Redis GEO plus a short-lived snapshot.

No passenger-facing read, nearby-driver search endpoint, or location broadcast
to passengers is enabled in this phase. The ride context does not yet exist to
prove an active ride and authorize the passenger/driver relationship. This is a
privacy boundary, not a missing public API.

## STOMP contract

- WebSocket endpoint: `/ws/driver-location`
- `CONNECT` must include `Authorization: Bearer <JWT>` as a STOMP native header.
  The token is decoded with the application's configured `JwtDecoder`.
- Authenticated driver sends to `/app/driver-location`.
- The payload contains latitude, longitude, speed in meters/second, heading,
  and the device recording timestamp. It contains no driver ID or passenger ID.
- The authenticated JWT subject is resolved against the user repository; the
  account must be active and have role `DRIVER`. Driver profile must be online
  and currently eligible.
- The only accepted subscription is the sender's private
  `/user/queue/location-ack`. Other destinations, including shared `/topic`
  destinations, are denied.
- Acknowledgments contain acceptance, timestamp, and a non-sensitive error
  code. They never echo coordinates, CPF, CNH, or credentials.

## Validation and rate limits

- Latitude range: `[-90, 90]`; longitude: `[-180, 180]`.
- Speed range: `[0, 100]` m/s; heading must be finite and is normalized to
  `[0, 360)`.
- Device timestamps may be at most 15 seconds old and at most 5 seconds in the
  future by default. These limits are configurable through `DRIVIO_LOCATION_MAXIMUM_AGE`
  and `DRIVIO_LOCATION_MAXIMUM_FUTURE_SKEW`.
- A driver may submit at most once per second using an atomic Redis lease. The
  limit is distributed across backend replicas.
- Snapshot expiration is calculated from `recordedAt + maximumAge`, not from a
  new full TTL at receipt. This prevents a delayed packet being retained longer
  than the freshness contract.

## Redis data model

- GEO index: `drivio:location:{drivers}:geo`
- Lease sorted set: `drivio:location:{drivers}:leases`
- Per-driver snapshot: `drivio:location:driver:<driver-uuid>`
- Location snapshot TTL: 20 seconds maximum, shortened to the remaining
  freshness lifetime for late packets.
- Lease entries expire at the location freshness deadline. An atomic Lua script
  removes expired members from GEO, the lease index, and their snapshots.
- GEO and lease keys share the `{drivers}` hash tag so the script can run on a
  Redis Cluster slot.
- Redis is ephemeral location state, not the business source of truth. No
  coordinate history is persisted to PostgreSQL in this phase.

## Local run and CI

From `backend/drivio-core`:

```powershell
docker compose up -d postgres redis
./mvnw.cmd verify
```

Compose protects local Redis with `REDIS_PASSWORD` (a development-only default
is supplied for a personal workstation). Override it outside personal local
development. The GitHub Actions Redis instance is an isolated ephemeral service
and has no externally reachable port.

## Security limitations and next phase

- The API currently provides no passenger read capability. Do not add a
  passenger WebSocket subscription or nearby-driver endpoint before Phase 6
  defines an active ride, its participants, and authorization checks.
- Phase 6 must create the ride lifecycle and an authorization port such as
  `CanPassengerTrackDriver` backed by an active ride relationship. The port
  should authorize every subscription and revoke it when the ride ends.
- The current `JwtDecoder` key material is generated at application startup by
  the existing authorization-server configuration. Multi-instance production
  deployment will require shared, rotated signing keys before horizontally
  scaling token issuance/validation.
- Redis production deployment needs TLS, network isolation, managed credentials,
  ACL/least-privilege users, memory/eviction policy, availability monitoring,
  and operational alerting before release.
- Scheduled lease cleanup catches Redis connection failures and logs a generic
  warning; location writes fail when Redis is unavailable and are not falsely
  acknowledged as stored.
