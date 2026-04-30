CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE medicines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid (),
    name VARCHAR(255) NOT NULL UNIQUE,
    unit VARCHAR(50) NOT NULL,
    price NUMERIC(12, 2),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_medicines_name ON medicines (name);

INSERT INTO
    medicines (name, unit, price)
VALUES ('Бамбайн ханд', 'уп', 3500.00),
    ('Аминоген', 'фл', 15600.00),
    ('Бинт', 'ш', 1930.00),
    ('Валидол', 'таб', 3500.00),
    ('Лористa', 'таб', 14000.00),
    (
        'Натрийн хлорид',
        'фл',
        2200.00
    );