CREATE TABLE products (
    id             BIGSERIAL      PRIMARY KEY,
    sku            VARCHAR(40)    NOT NULL UNIQUE,
    name           VARCHAR(200)   NOT NULL,
    description    VARCHAR(2000),
    price          NUMERIC(12, 2) NOT NULL CHECK (price > 0),
    currency       VARCHAR(3)     NOT NULL DEFAULT 'EGP',
    stock_quantity INTEGER        NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
    category       VARCHAR(60)    NOT NULL,
    active         BOOLEAN        NOT NULL DEFAULT TRUE,
    version        BIGINT         NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

-- The catalogue is almost always read by category and only for active rows,
-- so the index covers both predicates.
CREATE INDEX ix_products_category_active ON products (category, active);
CREATE INDEX ix_products_active ON products (active) WHERE active = TRUE;
