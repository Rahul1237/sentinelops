CREATE TABLE orders (
    id UUID PRIMARY KEY,
    customer_id VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    total_amount NUMERIC(19, 2) NOT NULL,
    currency CHAR(3) NOT NULL,
    idempotency_key VARCHAR(80) NOT NULL UNIQUE,
    request_fingerprint CHAR(64) NOT NULL,
    reservation_id UUID,
    payment_id UUID,
    failure_code VARCHAR(40),
    failure_reason VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT orders_total_non_negative CHECK (total_amount >= 0),
    CONSTRAINT orders_currency_iso CHECK (currency ~ '^[A-Z]{3}$')
);

CREATE TABLE order_lines (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL REFERENCES orders (id),
    sku VARCHAR(64) NOT NULL,
    quantity INTEGER NOT NULL,
    unit_amount NUMERIC(19, 2) NOT NULL,
    CONSTRAINT order_lines_quantity_positive CHECK (quantity > 0),
    CONSTRAINT order_lines_unit_non_negative CHECK (unit_amount >= 0),
    CONSTRAINT order_lines_sku_unique UNIQUE (order_id, sku)
);
