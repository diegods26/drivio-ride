# Backend Acceptance Review

## Decision

The backend MVP is technically complete for baseline backend-acceptance purposes:
identity, passenger profile, driver onboarding, location, ride lifecycle,
matching, simulated payments, notifications, ratings, administration and audit.
Frontend implementation may begin only after this review is approved as a
backend contract baseline.

## Acceptance evidence

- Flyway migrations V1 through V8 are applied successfully.
- Maven `verify` passes with 176 tests, zero failures and zero errors.
- PostgreSQL 17 and Redis 7 are active for local runtime and integration work.
- `/actuator/health` returns `UP`.
- Docker Compose validates and provides PostgreSQL/Redis healthchecks.
- Graceful shutdown is configured with a 20-second lifecycle timeout.
- `/actuator/health/liveness` and `/actuator/health/readiness` are covered by tests.

## Functional acceptance

- Registration and authentication enforce roles and CPF rules.
- Passenger profile and addresses are owner-scoped.
- Driver onboarding requires active vehicle and verified/current license before
  online availability.
- Location ingestion has freshness, future-skew and rate limiting boundaries.
- Ride lifecycle uses server-side transitions and optimistic locking.
- Matching creates explicit Redis offers and acceptance requires a live offer.
- Completed rides may be paid once through a simulated BRL adapter.
- Notifications are recipient-scoped and ratings are participant-scoped.
- Administrative operations are restricted and emit append-only audit events.

## Security and privacy acceptance

- Admin routes require `ROLE_ADMIN`.
- Ride participant operations reject unrelated actors.
- CPF is stored only as normalized digits and is not exposed by normal DTOs.
- Health details are not publicly displayed.
- OAuth2 resource-server security remains required for application APIs.
- Redis location and offers are ephemeral and not payment/history truth.

## Known production boundaries

The following items are not claimed as real production integrations:

- electronic CNH verification requires an authorized provider;
- payment gateway is explicitly simulated;
- notifications are persisted but do not use an external push/email/SMS provider;
- matching offer TTL is local Redis state and may require a distributed
  scheduler/queue for broader deployment;
- Prometheus registry was not included; metrics can be added with a compatible
  dependency and scrape policy later;
- observability lacks centralized logs, tracing and alert policies;
- CI/CD is not yet equipped with release promotion, secret management and
  infrastructure-as-code rollout;
- no external load/performance test or disaster-recovery run is claimed.

## Frontend entry criterion

Frontend planning may begin after approval of this document and Git integration
of the Fase 12 branch. Backend contracts, security boundaries and migrations
must remain stable and changes require new backend acceptance updates.
