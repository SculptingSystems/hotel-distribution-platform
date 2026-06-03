CREATE TABLE bookings (
    id               BIGSERIAL                   PRIMARY KEY,
    buyer_partner_id BIGINT                      NOT NULL REFERENCES partners(id),
    rate_plan_id     BIGINT                      NOT NULL REFERENCES rate_plans(id),
    check_in         DATE                        NOT NULL,
    check_out        DATE                        NOT NULL,
    rooms_booked     INTEGER                     NOT NULL,
    total_rate       NUMERIC(12,2)               NOT NULL,
    status           VARCHAR(50)                 NOT NULL DEFAULT 'CREATED',
    reference        VARCHAR(50)                 NOT NULL UNIQUE,
    created_at       TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_bookings_buyer ON bookings(buyer_partner_id);
CREATE INDEX idx_bookings_rate_plan ON bookings(rate_plan_id);
