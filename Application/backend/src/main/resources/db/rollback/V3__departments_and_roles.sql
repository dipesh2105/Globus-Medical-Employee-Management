DELETE FROM users WHERE username = 'j.doe';
ALTER TABLE users DROP CHECK chk_users_role;
ALTER TABLE employees DROP FOREIGN KEY fk_employees_department;
DROP TABLE departments;
