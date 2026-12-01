# Production Readiness

## Scope

Phase 11 hardens the backend before frontend work. It establishes explicit
container dependencies, graceful shutdown, health probes and reduced operational
logging noise.

## Health probes

The Actuator health endpoints expose only health and info:

- `/actuator/health` provides overall application health.
- `/actuator/health/liveness` indicates whether the process may remain running.
- `/actuator/health/readiness` indicates whether the process may receive traffic.

Health details are not exposed anonymously. The PostgreSQL and Redis components
remain protected by application security outside public infrastructure probes.

## Container dependencies

Docker Compose defines healthchecks for PostgreSQL and Redis:

- PostgreSQL uses `pg_isready` with the configured database and user.
- Redis uses `PING` with the configured password.
- Service retries and start periods prevent transient startup failures from being
  treated as application failures.

The application must use the same credentials and ports configured for the
runtime environment. Secrets remain environment variables and are not stored in
source control.

## Shutdown

The application uses graceful server shutdown with a 20-second lifecycle timeout.
Load balancers should stop routing before shutdown and wait for in-flight HTTP
and WebSocket work to finish.

## CI and verification

Production readiness changes require:

- full Maven `verify` on JDK 21;
- PostgreSQL 17 and Redis 7 available to integration tests;
- Actuator probe tests;
- Docker Compose configuration validation;
- no known critical dependency vulnerability accepted without a documented risk
  decision.

## Frontend boundary

Frontend implementation is deferred until Phase 12 completes a backend acceptance
review. The REST, WebSocket, security and API contracts must remain stable after
that review; frontend design or implementation does not begin during Phase 11.
