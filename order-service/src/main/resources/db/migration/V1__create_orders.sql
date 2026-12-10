CREATE TABLE orders (
    id               BIGSERIAL      PRIMARY KEY,
    order_number     VARCHAR(30)    NOT NULL UNIQUE,
    customer_id      BIGINT         NOT NULL,
    customer_email   VARCHAR(180)   NOT NULL,
    status           VARCHAR(20)    NOT NULL,
    total_amount     NUMERIC(12, 2) NOT NULL CHECK (total_amount >= 0),
    currency         VARCHAR(3)     NOT NULL DEFAULT 'EGP',
    shipping_address VARCHAR(500)   NOT NULL,
    version          BIGINT         NOT NULL DEFAULT 0,
    placed_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE TABLE order_items (
    id           BIGSERIAL      PRIMARY KEY,
    order_id     BIGINT         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    sku          VARCHAR(40)    NOT NULL,
    product_name VARCHAR(200)   NOT NULL,
    quantity     INTEGER        NOT NULL CHECK (quantity > 0),
    unit_price   NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0)
);

-- "My orders, newest first" is the most frequent query in the service.
CREATE INDEX ix_orders_customer_placed ON orders (customer_id, placed_at DESC);
CREATE INDEX ix_order_items_order ON order_items (order_id);
