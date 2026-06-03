CREATE TABLE properties (
    id          BIGSERIAL                   PRIMARY KEY,
    partner_id  BIGINT                      NOT NULL REFERENCES partners(id),
    name        VARCHAR(255)                NOT NULL,
    address     VARCHAR(500)                NOT NULL,
    city        VARCHAR(100)                NOT NULL,
    country     VARCHAR(100)                NOT NULL,
    star_rating SMALLINT                    CHECK (star_rating BETWEEN 1 AND 5),
    status      VARCHAR(50)                 NOT NULL DEFAULT 'PENDING_REVIEW',
    created_at  TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW()
);
