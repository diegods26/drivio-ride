# Simulated Payments

## Scope

Phase 8 adds a payment record per completed ride. It is a simulated payment
adapter, not a real processor integration. No card data or external credentials
are collected or stored.

## Domain rules

- A payment can be created only for a ride in `COMPLETED` status.
- The authenticated actor must be the ride passenger.
- The amount must be BRL and exactly match the ride's final fare.
- Each ride has at most one payment row.
- A simulated outcome may be success or failure.
- Payment events are append-only and persist independently.

## Lifecycle

```text
PENDING -> SUCCEEDED
PENDING -> FAILED
```

The aggregate emits `PAYMENT_CREATED` plus exactly one terminal event:
`PAYMENT_SUCCEEDED` or `PAYMENT_FAILED`.

## Persistence

Flyway migration V6 creates `payments` and `payment_events`.

- `payments.ride_id` is unique.
- `payments.passenger_id` is a foreign key to the IAM user.
- `payments.amount` and `payments.currency` are audited in BRL.
- `payment_events` is append-only by application convention and indexed by
  payment and occurrence time.

## API

- `POST /api/v1/payments/rides/{rideId}` processes a simulated payment.
- `GET /api/v1/payments/rides/{rideId}` reads the passenger-owned payment.

The request requires `simulatedSuccess`. This flag controls only the local
simulation and must never be accepted as an external payment guarantee.
