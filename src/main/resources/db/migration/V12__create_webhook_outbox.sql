-- Transactional Outbox: webhook events written in the same DB transaction as the booking change.
-- A scheduler reads this table and delivers events, retrying on failure with exponential backoff.
CREATE TABLE webhook_outbox (
    id            BIGSERIAL                   PRIMARY KEY,
    partner_id    BIGINT                      NOT NULL REFERENCES partners(id),
    event_type    VARCHAR(100)                NOT NULL,
    payload       TEXT                        NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW(),
    delivered_at  TIMESTAMP WITH TIME ZONE,
    retry_count   INT                         NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMP WITH TIME ZONE    NOT NULL DEFAULT NOW()
);

-- Index on undelivered entries sorted by next attempt time — used by the scheduler query
CREATE INDEX idx_webhook_outbox_pending ON webhook_outbox(next_retry_at)
    WHERE delivered_at IS NULL;
