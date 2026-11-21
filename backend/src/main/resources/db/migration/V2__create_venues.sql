CREATE TABLE venues (
                        id           BIGINT       NOT NULL AUTO_INCREMENT,
                        organizer_id BIGINT       NOT NULL,
                        name         VARCHAR(150) NOT NULL,
                        address      VARCHAR(255) NOT NULL,
                        city         VARCHAR(100) NOT NULL,
                        created_at   DATETIME(6)  NOT NULL,
                        updated_at   DATETIME(6)  NOT NULL,
                        PRIMARY KEY (id),
                        CONSTRAINT uk_venues_organizer_name UNIQUE (organizer_id, name),
                        CONSTRAINT fk_venues_organizer FOREIGN KEY (organizer_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_venues_city ON venues (city);

CREATE TABLE venue_sections (
                                id            BIGINT       NOT NULL AUTO_INCREMENT,
                                venue_id      BIGINT       NOT NULL,
                                name          VARCHAR(100) NOT NULL,
                                row_count     INT          NOT NULL,
                                seats_per_row INT          NOT NULL,
                                created_at    DATETIME(6)  NOT NULL,
                                updated_at    DATETIME(6)  NOT NULL,
                                PRIMARY KEY (id),
                                CONSTRAINT uk_venue_sections_name UNIQUE (venue_id, name),
                                CONSTRAINT fk_venue_sections_venue FOREIGN KEY (venue_id) REFERENCES venues (id) ON DELETE CASCADE,
                                CONSTRAINT chk_venue_sections_rows CHECK (row_count BETWEEN 1 AND 26),
                                CONSTRAINT chk_venue_sections_seats CHECK (seats_per_row BETWEEN 1 AND 50)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE venue_seats (
                             id          BIGINT     NOT NULL AUTO_INCREMENT,
                             section_id  BIGINT     NOT NULL,
                             row_label   VARCHAR(5) NOT NULL,
                             seat_number INT        NOT NULL,
                             PRIMARY KEY (id),
                             CONSTRAINT uk_venue_seats_position UNIQUE (section_id, row_label, seat_number),
                             CONSTRAINT fk_venue_seats_section FOREIGN KEY (section_id) REFERENCES venue_sections (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;