package com.app.employee;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, String> {
    /**
     * Case-insensitive lookup done in the query itself, so behaviour is the same on MySQL
     * (case-insensitive collation) and TiDB (case-sensitive utf8mb4_bin by default).
     */
    Optional<Department> findFirstByNameIgnoreCase(String name);
}
