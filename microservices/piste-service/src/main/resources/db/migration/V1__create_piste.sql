CREATE TABLE piste (
    num_piste BIGINT NOT NULL AUTO_INCREMENT,
    name_piste VARCHAR(120) NOT NULL,
    color VARCHAR(12) NOT NULL,
    length INT NOT NULL,
    slope INT NOT NULL,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (num_piste),
    INDEX idx_piste_catalog (archived, num_piste)
);
