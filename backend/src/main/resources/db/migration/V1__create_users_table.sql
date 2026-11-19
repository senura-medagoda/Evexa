CREATE TABLE users (
                       id            BIGINT       NOT NULL AUTO_INCREMENT,
                       full_name     VARCHAR(100) NOT NULL,
                       email         VARCHAR(150) NOT NULL,
                       password_hash VARCHAR(100) NOT NULL,
                       role          VARCHAR(20)  NOT NULL,
                       status        VARCHAR(20)  NOT NULL,
                       created_at    DATETIME(6)  NOT NULL,
                       updated_at    DATETIME(6)  NOT NULL,
                       PRIMARY KEY (id),
                       CONSTRAINT uk_users_email UNIQUE (email),
                       CONSTRAINT chk_users_role CHECK (role IN ('CUSTOMER', 'ORGANIZER', 'STAFF', 'ADMIN')),
                       CONSTRAINT chk_users_status CHECK (status IN ('ACTIVE', 'PENDING_APPROVAL', 'BLOCKED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX idx_users_status ON users (status);