CREATE TABLE notifications (
    id          BIGSERIAL     PRIMARY KEY,
    event_key   VARCHAR(80)   NOT NULL UNIQUE,
    recipient   VARCHAR(180)  NOT NULL,
    customer_id BIGINT,
    channel     VARCHAR(10)   NOT NULL,
    subject     VARCHAR(200)  NOT NULL,
    body        VARCHAR(2000) NOT NULL,
    sent        BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    sent_at     TIMESTAMPTZ
);

-- event_key is UNIQUE above: that constraint is what makes the consumer idempotent when
-- RabbitMQ redelivers a message.
CREATE INDEX ix_notifications_customer ON notifications (customer_id, created_at DESC);
