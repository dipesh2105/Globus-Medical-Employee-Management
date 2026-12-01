-- Fails if a removed employee's email has since been reused; resolve those rows first.
ALTER TABLE employees ADD CONSTRAINT uk_employees_email UNIQUE (email);
ALTER TABLE employees DROP INDEX uk_employees_active_email;
ALTER TABLE employees DROP COLUMN active_email;
