CREATE TABLE ticket_categories (
                                   id         BIGINT        NOT NULL AUTO_INCREMENT,
                                   event_id   BIGINT        NOT NULL,
                                   section_id BIGINT        NOT NULL,
                                   name       VARCHAR(100)  NOT NULL,
                                   price      DECIMAL(10,2) NOT NULL,
                                   created_at DATETIME(6)   NOT NULL,
                                   updated_at DATETIME(6)   NOT NULL,
                                   PRIMARY KEY (id),
                                   CONSTRAINT uk_ticket_categories_event_name UNIQUE (event_id, name),
                                   CONSTRAINT uk_ticket_categories_event_section UNIQUE (event_id, section_id),
                                   CONSTRAINT fk_ticket_categories_event FOREIGN KEY (event_id) REFERENCES events (id),
                                   CONSTRAINT fk_ticket_categories_section FOREIGN KEY (section_id) REFERENCES venue_sections (id),
                                   CONSTRAINT chk_ticket_categories_price CHECK (price >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;