CREATE TABLE subscription (
    num_sub BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    start_date DATE NOT NULL,
    end_date DATE,
    price DECIMAL(12,2) NOT NULL,
    type_sub VARCHAR(16) NOT NULL,
    INDEX idx_subscription_type_dates (type_sub, start_date)
);

CREATE TABLE skier (
    num_skier BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    first_name VARCHAR(120) NOT NULL,
    last_name VARCHAR(120) NOT NULL,
    date_of_birth DATE NOT NULL,
    city VARCHAR(120),
    subscription_id BIGINT UNIQUE,
    CONSTRAINT fk_skier_subscription FOREIGN KEY (subscription_id) REFERENCES subscription (num_sub)
);

CREATE TABLE skier_piste (
    skier_id BIGINT NOT NULL,
    piste_id BIGINT NOT NULL,
    PRIMARY KEY (skier_id, piste_id),
    CONSTRAINT fk_skier_piste_skier FOREIGN KEY (skier_id) REFERENCES skier (num_skier) ON DELETE CASCADE
);
