CREATE TABLE inventory (
    id              BIGSERIAL                   PRIMARY KEY,
    rate_plan_id    BIGINT                      NOT NULL REFERENCES rate_plans(id),
    date            DATE                        NOT NULL,
    available_rooms INTEGER                     NOT NULL,
    rate            NUMERIC(10,2),
    created_at      TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_inventory_rate_plan_date UNIQUE (rate_plan_id, date)
);

CREATE INDEX idx_inventory_date ON inventory(date);
