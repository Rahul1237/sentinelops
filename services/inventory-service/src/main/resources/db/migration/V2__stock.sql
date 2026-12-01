CREATE TABLE stock_items (
    sku VARCHAR(64) PRIMARY KEY,
    available INTEGER NOT NULL,
    reserved INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT stock_available_non_negative CHECK (available >= 0),
    CONSTRAINT stock_reserved_non_negative CHECK (reserved >= 0)
);

CREATE TABLE reservations (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE reservation_lines (
    id UUID PRIMARY KEY,
    reservation_id UUID NOT NULL REFERENCES reservations (id),
    sku VARCHAR(64) NOT NULL,
    quantity INTEGER NOT NULL,
    CONSTRAINT reservation_lines_quantity_positive CHECK (quantity > 0),
    CONSTRAINT reservation_lines_sku_unique UNIQUE (reservation_id, sku)
);

INSERT INTO stock_items (sku, available, reserved) VALUES
    ('WIDGET-1', 100, 0),
    ('WIDGET-2', 50, 0);
