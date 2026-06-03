CREATE TABLE partners (
    id         BIGSERIAL                   PRIMARY KEY,
    name       VARCHAR(255)                NOT NULL,
    email      VARCHAR(255)                NOT NULL UNIQUE,
    type       VARCHAR(50)                 NOT NULL,
    status     VARCHAR(50)                 NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW()
);
