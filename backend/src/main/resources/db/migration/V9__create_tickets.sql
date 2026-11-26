CREATE TABLE tickets (
                         id              BIGINT      NOT NULL AUTO_INCREMENT,
                         booking_id      BIGINT      NOT NULL,
                         booking_item_id BIGINT      NOT NULL,
                         event_id        BIGINT      NOT NULL,
    -- ascii_bin = case-sensitive comparison: "ABC" and "abc" are different codes.
                         code            VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                         status          VARCHAR(20) NOT NULL,
                         used_at         DATETIME(6) NULL,
                         checked_in_by   BIGINT      NULL,
                         created_at      DATETIME(6) NOT NULL,
                         updated_at      DATETIME(6) NOT NULL,
                         PRIMARY KEY (id),
                         CONSTRAINT uk_tickets_code UNIQUE (code),
                         CONSTRAINT uk_tickets_booking_item UNIQUE (booking_item_id),
                         CONSTRAINT fk_tickets_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
                         CONSTRAINT fk_tickets_booking_item FOREIGN KEY (booking_item_id) REFERENCES booking_items (id),
                         CONSTRAINT fk_tickets_event FOREIGN KEY (event_id) REFERENCES events (id),
                         CONSTRAINT fk_tickets_checked_in_by FOREIGN KEY (checked_in_by) REFERENCES users (id),
                         CONSTRAINT chk_tickets_status CHECK (status IN ('ACTIVE', 'USED', 'CANCELLED')),
                         CONSTRAINT chk_tickets_used CHECK (
                             (status = 'USED' AND used_at IS NOT NULL) OR (status <> 'USED' AND used_at IS NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_tickets_booking ON tickets (booking_id);
CREATE INDEX idx_tickets_event_status ON tickets (event_id, status);