CREATE TABLE event_seats (
                             id                 BIGINT        NOT NULL AUTO_INCREMENT,
                             event_id           BIGINT        NOT NULL,
                             venue_seat_id      BIGINT        NOT NULL,
                             ticket_category_id BIGINT        NOT NULL,
                             section_name       VARCHAR(100)  NOT NULL,
                             row_label          VARCHAR(5)    NOT NULL,
                             seat_number        INT           NOT NULL,
                             category_name      VARCHAR(100)  NOT NULL,
                             price              DECIMAL(10,2) NOT NULL,
                             status             VARCHAR(20)   NOT NULL,
                             held_until         DATETIME(6)   NULL,
                             booking_id         BIGINT        NULL,
                             version            BIGINT        NOT NULL,
                             created_at         DATETIME(6)   NOT NULL,
                             updated_at         DATETIME(6)   NOT NULL,
                             PRIMARY KEY (id),
                             CONSTRAINT uk_event_seats_event_seat UNIQUE (event_id, venue_seat_id),
                             CONSTRAINT fk_event_seats_event FOREIGN KEY (event_id) REFERENCES events (id),
                             CONSTRAINT fk_event_seats_venue_seat FOREIGN KEY (venue_seat_id) REFERENCES venue_seats (id),
                             CONSTRAINT fk_event_seats_category FOREIGN KEY (ticket_category_id) REFERENCES ticket_categories (id),
                             CONSTRAINT fk_event_seats_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
                             CONSTRAINT chk_event_seats_status CHECK (status IN ('AVAILABLE', 'HELD', 'SOLD')),
    -- A HELD seat must carry an expiry; AVAILABLE and SOLD seats must not.
                             CONSTRAINT chk_event_seats_state CHECK (
                                 (status = 'AVAILABLE' AND held_until IS NULL)
                                     OR (status = 'HELD' AND held_until IS NOT NULL)
                                     OR (status = 'SOLD' AND held_until IS NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- The seat map and "count available seats" read by event and status.
CREATE INDEX idx_event_seats_event_status ON event_seats (event_id, status);