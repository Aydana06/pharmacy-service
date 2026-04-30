CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Нөөц: medicine_id нь medicine-service-ийн UUID (foreign key биш)
CREATE TABLE stocks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid (),
    medicine_id UUID NOT NULL,
    medicine_name VARCHAR(255) NOT NULL,
    quantity INT NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    location VARCHAR(50) NOT NULL DEFAULT 'pharmacy',
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE (medicine_id, location)
);

CREATE TABLE stock_receipts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid (),
    medicine_id UUID NOT NULL,
    medicine_name VARCHAR(255) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    received_by UUID NOT NULL,
    received_at TIMESTAMP NOT NULL DEFAULT NOW(),
    note TEXT,
    message_id VARCHAR(100) UNIQUE -- idempotency: RabbitMQ message ID
);

CREATE INDEX idx_stocks_medicine_id ON stocks (medicine_id);

CREATE INDEX idx_stocks_low_quantity ON stocks (quantity);

CREATE INDEX idx_receipts_received_at ON stock_receipts (received_at);