CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Зарцуулалтын бүртгэл
-- medicine_id нь medicine-service-ийн UUID (cross-service ref, FK биш)
CREATE TABLE consumptions (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    medicine_id  UUID         NOT NULL,
    medicine_name VARCHAR(255) NOT NULL,
    quantity     INT          NOT NULL CHECK (quantity > 0),
    treatment_id UUID,
    nurse_id     UUID         NOT NULL,
    consumed_at  TIMESTAMP    NOT NULL DEFAULT NOW(),
    note         TEXT,
    message_id   VARCHAR(100) UNIQUE  -- idempotency key
);

-- Тайлангийн query хурдасгах индексүүд
CREATE INDEX idx_consumptions_consumed_at  ON consumptions(consumed_at);
CREATE INDEX idx_consumptions_medicine_id  ON consumptions(medicine_id);
CREATE INDEX idx_consumptions_nurse_id     ON consumptions(nurse_id);
CREATE INDEX idx_consumptions_treatment_id ON consumptions(treatment_id);
