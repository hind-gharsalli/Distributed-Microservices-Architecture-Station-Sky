CREATE TABLE instructor (
    num_instructor BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    first_name VARCHAR(120) NOT NULL,
    last_name VARCHAR(120) NOT NULL,
    date_of_hire DATE
);

CREATE TABLE course (
    num_course BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    level INT NOT NULL,
    type_course VARCHAR(24) NOT NULL,
    support VARCHAR(12) NOT NULL,
    price DECIMAL(12,2),
    time_slot INT NOT NULL,
    instructor_id BIGINT,
    CONSTRAINT fk_course_instructor FOREIGN KEY (instructor_id) REFERENCES instructor (num_instructor),
    INDEX idx_course_instructor_support (instructor_id, support)
);
