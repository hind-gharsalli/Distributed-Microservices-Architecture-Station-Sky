CREATE TABLE session_capacity (
    course_id BIGINT NOT NULL,
    iso_year SMALLINT NOT NULL,
    iso_week TINYINT NOT NULL,
    PRIMARY KEY (course_id, iso_year, iso_week)
);

CREATE TABLE registration (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    skier_id BIGINT NOT NULL,
    course_id BIGINT,
    iso_year SMALLINT,
    iso_week TINYINT NOT NULL,
    state VARCHAR(20) NOT NULL,
    confirmed_marker TINYINT GENERATED ALWAYS AS (IF(state = 'CONFIRMED', 1, NULL)) STORED,
    UNIQUE (skier_id, course_id, iso_year, iso_week, confirmed_marker),
    INDEX idx_registration_session (course_id, iso_year, iso_week, state)
);

CREATE TABLE registration_command (
    command_key VARCHAR(128) COLLATE utf8mb4_bin PRIMARY KEY,
    fingerprint CHAR(64) NOT NULL,
    registration_id BIGINT,
    FOREIGN KEY (registration_id) REFERENCES registration(id)
);

CREATE TABLE registration_outbox (
    registration_id BIGINT PRIMARY KEY,
    FOREIGN KEY (registration_id) REFERENCES registration(id)
);

CREATE TABLE registration_view (
    id BIGINT PRIMARY KEY,
    skier_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    iso_year SMALLINT NOT NULL,
    iso_week TINYINT NOT NULL,
    INDEX idx_view_course (course_id, iso_year, iso_week),
    INDEX idx_view_skier (skier_id)
);
