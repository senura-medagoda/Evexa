CREATE TABLE booking_items (
                               id            BIGINT        NOT NULL AUTO_INCREMENT,
                               booking_id    BIGINT        NOT NULL,
                               event_seat_id BIGINT        NOT NULL,
                               section_name  VARCHAR(100)  NOT NULL,
                               row_label     VARCHAR(5)    NOT NULL,
                               seat_number   INT           NOT NULL,
                               category_name VARCHAR(100)  NOT NULL,
                               price         DECIMAL(10,2) NOT NULL,
                               created_at    DATETIME(6)   NOT NULL,
                               updated_at    DATETIME(6)   NOT NULL,
                               PRIMARY KEY (id),
                               CONSTRAINT uk_booking_items_booking_seat UNIQUE (booking_id, event_seat_id),
                               CONSTRAINT fk_booking_items_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
                               CONSTRAINT fk_booking_items_event_seat FOREIGN KEY (event_seat_id) REFERENCES event_seats (id),
                               CONSTRAINT chk_booking_items_price CHECK (price >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE payments (
                          id                BIGINT        NOT NULL AUTO_INCREMENT,
                          booking_id        BIGINT        NOT NULL,
                          amount            DECIMAL(10,2) NOT NULL,
                          currency          VARCHAR(3)    NOT NULL,
                          status            VARCHAR(20)   NOT NULL,
                          gateway_reference VARCHAR(100)  NULL,
                          failure_reason    VARCHAR(255)  NULL,
                          idempotency_key   VARCHAR(64)   NOT NULL,
                          created_at        DATETIME(6)   NOT NULL,
                          updated_at        DATETIME(6)   NOT NULL,
                          PRIMARY KEY (id),
                          CONSTRAINT uk_payments_booking_key UNIQUE (booking_id, idempotency_key),
                          CONSTRAINT fk_payments_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
                          CONSTRAINT chk_payments_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'REFUNDED')),
                          CONSTRAINT chk_payments_amount CHECK (amount >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;