-- ---------- payments: from "charge now" to "redirect + webhook" ----------
ALTER TABLE payments ADD COLUMN order_id VARCHAR(40) NULL;
ALTER TABLE payments ADD COLUMN refund_reference VARCHAR(100) NULL;
ALTER TABLE payments ADD COLUMN refund_attempts INT NOT NULL DEFAULT 0;
ALTER TABLE payments ADD COLUMN refunded_at DATETIME(6) NULL;

-- Rows created by the Day 3 mock gateway get a placeholder order id.
UPDATE payments SET order_id = CONCAT('LEGACY-', id) WHERE order_id IS NULL;
ALTER TABLE payments MODIFY order_id VARCHAR(40) NOT NULL;
ALTER TABLE payments ADD CONSTRAINT uk_payments_order_id UNIQUE (order_id);

-- The foreign key on booking_id was using the (booking_id, idempotency_key) unique index.
-- MySQL refuses to drop an index a foreign key needs, so give the key its own index first.
CREATE INDEX idx_payments_booking ON payments (booking_id);
ALTER TABLE payments DROP INDEX uk_payments_booking_key;
ALTER TABLE payments DROP COLUMN idempotency_key;

ALTER TABLE payments DROP CHECK chk_payments_status;
ALTER TABLE payments ADD CONSTRAINT chk_payments_status CHECK (status IN
                                                               ('PENDING', 'SUCCEEDED', 'FAILED', 'REFUND_PENDING', 'REFUNDED', 'REFUND_FAILED'));

-- The refund job looks for REFUND_PENDING rows that still have attempts left.
CREATE INDEX idx_payments_status_attempts ON payments (status, refund_attempts);

-- ---------- users: soft delete ----------
ALTER TABLE users DROP CHECK chk_users_status;
ALTER TABLE users ADD CONSTRAINT chk_users_status CHECK (status IN
                                                         ('ACTIVE', 'PENDING_APPROVAL', 'BLOCKED', 'DELETED'));