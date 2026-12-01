CREATE TABLE payments (
    id UUID PRIMARY KEY,
    ride_id UUID NOT NULL UNIQUE,
    passenger_id UUID NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency CHAR(3) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_payments_ride FOREIGN KEY (ride_id) REFERENCES rides (id),
    CONSTRAINT fk_payments_passenger FOREIGN KEY (passenger_id) REFERENCES users (id),
    CONSTRAINT ck_payments_amount CHECK (amount >= 0),
    CONSTRAINT ck_payments_currency CHECK (currency = 'BRL'),
    CONSTRAINT ck_payments_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED'))
);

CREATE TABLE payment_events (
    id UUID PRIMARY KEY,
    payment_id UUID NOT NULL,
    event_type VARCHAR(30) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_payment_events_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT ck_payment_events_type CHECK (event_type IN (
        'PAYMENT_CREATED', 'PAYMENT_SUCCEEDED', 'PAYMENT_FAILED'
    ))
);

CREATE INDEX ix_payment_events_payment
    ON payment_events (payment_id, occurred_at ASC);
