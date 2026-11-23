CREATE TABLE bookings (
                          id           BIGINT        NOT NULL AUTO_INCREMENT,
                          customer_id  BIGINT        NOT NULL,
                          event_id     BIGINT        NOT NULL,
                          status       VARCHAR(20)   NOT NULL,
                          total_amount DECIMAL(10,2) NOT NULL,
                          expires_at   DATETIME(6)   NOT NULL,
                          confirmed_at DATETIME(6)   NULL,
                          created_at   DATETIME(6)   NOT NULL,
                          updated_at   DATETIME(6)   NOT NULL,
                          PRIMARY KEY (id),
                          CONSTRAINT fk_bookings_customer FOREIGN KEY (customer_id) REFERENCES users (id),
                          CONSTRAINT fk_bookings_event FOREIGN KEY (event_id) REFERENCES events (id),
                          CONSTRAINT chk_bookings_status CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED', 'EXPIRED')),
                          CONSTRAINT chk_bookings_total CHECK (total_amount >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- The expiry job looks for PENDING bookings whose time has run out.
CREATE INDEX idx_bookings_status_expires ON bookings (status, expires_at);
-- "How many unpaid bookings does this customer have?"
CREATE INDEX idx_bookings_customer_status ON bookings (customer_id, status);