package com.app.employee;

import java.util.List;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {
    /** Only active employees hold their email; a removed employee's email can be reused (see V4). */
    boolean existsByEmailIgnoreCaseAndDeletedAtIsNull(String email);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot(String email, Long id);

    @Query("select e.status, count(e) from Employee e where e.deletedAt is null group by e.status")
    List<Object[]> countActiveEmployeesByStatus();

    @Query("select e.department, count(e) from Employee e where e.deletedAt is null group by e.department")
    List<Object[]> countActiveEmployeesByDepartment();

    long countByDeletedAtIsNull();

    @Query("""
            select count(e) from Employee e
            where e.deletedAt is null
              and (:createdFrom is null or e.createdAt >= :createdFrom)
              and (:createdBefore is null or e.createdAt < :createdBefore)
            """)
    long countForSummary(@Param("createdFrom") Instant createdFrom, @Param("createdBefore") Instant createdBefore);

    @Query("""
            select e.status, count(e) from Employee e
            where e.deletedAt is null
              and (:createdFrom is null or e.createdAt >= :createdFrom)
              and (:createdBefore is null or e.createdAt < :createdBefore)
            group by e.status
            """)
    List<Object[]> countByStatusForSummary(
            @Param("createdFrom") Instant createdFrom, @Param("createdBefore") Instant createdBefore);

    @Query("""
            select e.department, count(e) from Employee e
            where e.deletedAt is null
              and (:createdFrom is null or e.createdAt >= :createdFrom)
              and (:createdBefore is null or e.createdAt < :createdBefore)
            group by e.department
            """)
    List<Object[]> countByDepartmentForSummary(
            @Param("createdFrom") Instant createdFrom, @Param("createdBefore") Instant createdBefore);

    /** Rows of [year, month, count] for records created in the range, oldest month first. */
    @Query("""
            select year(e.createdAt), month(e.createdAt), count(e) from Employee e
            where e.deletedAt is null
              and (:createdFrom is null or e.createdAt >= :createdFrom)
              and (:createdBefore is null or e.createdAt < :createdBefore)
            group by year(e.createdAt), month(e.createdAt)
            order by year(e.createdAt), month(e.createdAt)
            """)
    List<Object[]> countByCreatedMonthForSummary(
            @Param("createdFrom") Instant createdFrom, @Param("createdBefore") Instant createdBefore);
}
