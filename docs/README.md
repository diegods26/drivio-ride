# Drivio Ride Documentation

The planning source is `Project Drivio Planejamento.pdf`. The Markdown documents
below turn its product and architecture decisions into a maintainable baseline.
When a decision changes, update the relevant document and record significant
trade-offs in `adr/`.

## Baseline

- [Product vision and MVP](01-product-vision.md)
- [Domain boundaries and business rules](02-domain-and-business-rules.md)
- [Architecture](03-architecture.md)
- [Security baseline](04-security-baseline.md)
- [Delivery and quality](05-delivery-and-quality.md)
- [ADR-0001: Modular monolith](adr/ADR-0001-modular-monolith.md)
- [ADR-0002: Framework-independent domain](adr/ADR-0002-framework-independent-domain.md)
- [ADR-0003: Public-client OAuth security](adr/ADR-0003-public-client-oauth.md)
- [ADR-0004: Official driver-license verification](adr/ADR-0004-official-driver-license-verification.md)
- [Driver location security and operations](06-driver-location.md)
- [Ride lifecycle](07-ride-lifecycle.md)
- [Driver matching and Redis offers](08-driver-matching.md)
- [Simulated payments and payment events](09-simulated-payments.md)
- [Notifications and ratings](10-notifications-and-ratings.md)
- [Administration and audit trail](11-administration-and-audit.md)
- [Production readiness](12-production-readiness.md)
- [Backend acceptance review](13-backend-acceptance.md)
- [React Native frontend architecture](14-react-native-architecture.md)

## Current implementation position

The backend currently contains identity/access, passenger self-service profile
and Brazilian addresses, driver onboarding/vehicle review, and authenticated
STOMP/Redis location ingestion. It also contains ride request, fare snapshot,
lifecycle transitions, persistence, participant authorization and the protected
location read. Passenger location reads require an active ride relationship.
Electronic CNH verification is not configured; administrators can record a
manual review, while the electronic verifier fails closed. Ride matching uses
explicit Redis offers for eligible nearby drivers, so acceptance requires both
an assigned driver and a live offer. Completed rides can be paid once through a
simulated BRL payment adapter with persisted success/failure events. Private
in-app notifications and bilateral 1-5 ride ratings are persisted and scoped to
participants. Administrative approval actions emit append-only audit events and
broader production observability remains planned.

The package directories for some planned contexts are placeholders, not
implemented features. Frontend work is intentionally deferred until the Fase 12
backend acceptance review is approved and integrated.

## Delivery phases

The roadmap follows the source plan while using a modular monolith as the first
deployment unit:

1. Foundation and architecture baseline.
2. Identity and access, including secure passenger/driver registration.
3. Passenger profile and account capabilities.
4. Driver onboarding, documents, vehicle, approval, and availability.
5. Location updates and privacy boundaries.
6. Ride lifecycle, pricing estimate, and ride history.
7. Driver matching and concurrency controls.
8. Simulated payment and payment events.
9. Notifications and ratings.
10. Administrative operations and audit trail.
11. Observability, resilience, CI/CD hardening, and production readiness.
12. Backend acceptance review; only then begin frontend planning.

Each phase is implemented on a dedicated feature branch, validated, committed,
and presented for review before the next phase begins.