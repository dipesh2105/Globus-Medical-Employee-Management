-- Email must be unique among active employees only, so a removed (soft-deleted) employee's
-- email can be reused. The generated column holds the email while the row is active and NULL
-- once deleted; a UNIQUE index allows any number of NULLs.
ALTER TABLE employees
    ADD COLUMN active_email VARCHAR(254)
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL THEN email END) STORED;

ALTER TABLE employees
    ADD CONSTRAINT uk_employees_active_email UNIQUE (active_email);

ALTER TABLE employees
    DROP INDEX uk_employees_email;
