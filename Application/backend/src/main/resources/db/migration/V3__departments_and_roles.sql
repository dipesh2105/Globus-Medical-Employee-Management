-- Departments become a lookup table referenced by employees (FK).
CREATE TABLE departments (
    name VARCHAR(120) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_departments PRIMARY KEY (name)
);

INSERT INTO departments (name)
SELECT DISTINCT department FROM employees;

ALTER TABLE employees
    ADD CONSTRAINT fk_employees_department
    FOREIGN KEY (department) REFERENCES departments (name)
    ON UPDATE CASCADE;

-- Roles are restricted to the two the application understands.
UPDATE users SET role = 'ADMIN' WHERE role NOT IN ('ADMIN', 'USER');

ALTER TABLE users
    ADD CONSTRAINT chk_users_role CHECK (role IN ('ADMIN', 'USER'));

-- Read-only demo account (password: password123, same BCrypt hash as the admin seed).
INSERT INTO users (username, password_hash, role, enabled)
VALUES ('j.doe', '$2a$10$g/mkEUnvUGPvdaJQyEs2o.5k6dei58NBpqguPfExbxalB2dwceoMG', 'USER', TRUE);
