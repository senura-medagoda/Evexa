CREATE TABLE events (
                        id           BIGINT        NOT NULL AUTO_INCREMENT,
                        organizer_id BIGINT        NOT NULL,
                        venue_id     BIGINT        NOT NULL,
                        title        VARCHAR(200)  NOT NULL,
                        description  VARCHAR(2000) NULL,
                        category     VARCHAR(20)   NOT NULL,
                        status       VARCHAR(20)   NOT NULL,
                        start_time   DATETIME(6)   NOT NULL,
                        end_time     DATETIME(6)   NOT NULL,
                        poster_url   VARCHAR(500)  NULL,
                        created_at   DATETIME(6)   NOT NULL,
                        updated_at   DATETIME(6)   NOT NULL,
                        PRIMARY KEY (id),
                        CONSTRAINT fk_events_organizer FOREIGN KEY (organizer_id) REFERENCES users (id),
                        CONSTRAINT fk_events_venue FOREIGN KEY (venue_id) REFERENCES venues (id),
                        CONSTRAINT chk_events_times CHECK (end_time > start_time),
                        CONSTRAINT chk_events_category CHECK (category IN ('CONCERT', 'MOVIE', 'SPORTS', 'CONFERENCE', 'THEATRE', 'OTHER')),
                        CONSTRAINT chk_events_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CANCELLED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- The public browse page filters on status and sorts by start time.
CREATE INDEX idx_events_status_start ON events (status, start_time);