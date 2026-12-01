CREATE TABLE users (
    username VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(40) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_users PRIMARY KEY (username)
);

INSERT INTO users (username, password_hash, role, enabled)
VALUES ('av.chen', '$2a$10$g/mkEUnvUGPvdaJQyEs2o.5k6dei58NBpqguPfExbxalB2dwceoMG', 'ADMIN', TRUE);
