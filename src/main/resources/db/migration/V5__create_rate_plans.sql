CREATE TABLE rate_plans (
    id                  BIGSERIAL                   PRIMARY KEY,
    room_type_id        BIGINT                      NOT NULL REFERENCES room_types(id),
    name                VARCHAR(255)                NOT NULL,
    description         TEXT,
    cancellation_policy VARCHAR(50)                 NOT NULL,
    meal_plan           VARCHAR(50)                 NOT NULL DEFAULT 'ROOM_ONLY',
    base_rate           NUMERIC(10,2)               NOT NULL,
    status              VARCHAR(50)                 NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW()
);
