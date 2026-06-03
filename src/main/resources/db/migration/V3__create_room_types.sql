CREATE TABLE room_types (
    id            BIGSERIAL                   PRIMARY KEY,
    property_id   BIGINT                      NOT NULL REFERENCES properties(id),
    name          VARCHAR(255)                NOT NULL,
    description   TEXT,
    max_occupancy INT                         NOT NULL,
    size_sqm      NUMERIC(6,2),
    created_at    TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW()
);
