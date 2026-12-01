package com.app.report;

import com.app.employee.Employee;
import com.app.employee.EmployeeFilter;
import com.app.employee.EmployeePageResponse;
import com.app.employee.EmployeeRepository;
import com.app.employee.EmployeeResponse;
import com.app.employee.EmployeeSpecifications;
import com.app.employee.EmployeeStatus;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final EmployeeRepository employeeRepository;

    public ReportService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    @Transactional(readOnly = true)
    public EmployeePageResponse findEmployees(
            String search, String department, EmployeeStatus status,
            Instant createdFrom, Instant createdBefore, @NonNull Pageable pageable) {
        EmployeeFilter filter = new EmployeeFilter(search, department, status, createdFrom, createdBefore);
        Page<Employee> employees = employeeRepository.findAll(EmployeeSpecifications.matching(filter), pageable);
        return EmployeePageResponse.from(employees);
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> exportEmployees(
            String search, String department, EmployeeStatus status, Instant createdFrom, Instant createdBefore) {
        EmployeeFilter filter = new EmployeeFilter(search, department, status, createdFrom, createdBefore);
        Specification<Employee> specification = EmployeeSpecifications.matching(filter);
        return employeeRepository.findAll(specification, Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(EmployeeResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReportSummaryResponse summary(Instant createdFrom, Instant createdBefore) {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Object[] row : employeeRepository.countByStatusForSummary(createdFrom, createdBefore)) {
            byStatus.put(((EmployeeStatus) row[0]).label(), ((Number) row[1]).longValue());
        }

        Map<String, Long> byDepartment = new LinkedHashMap<>();
        for (Object[] row : employeeRepository.countByDepartmentForSummary(createdFrom, createdBefore)) {
            byDepartment.put((String) row[0], ((Number) row[1]).longValue());
        }

        Map<String, Long> byMonth = new LinkedHashMap<>();
        for (Object[] row : employeeRepository.countByCreatedMonthForSummary(createdFrom, createdBefore)) {
            String month = String.format("%04d-%02d", ((Number) row[0]).intValue(), ((Number) row[1]).intValue());
            byMonth.put(month, ((Number) row[2]).longValue());
        }

        long total = employeeRepository.countForSummary(createdFrom, createdBefore);
        return new ReportSummaryResponse(total, byStatus, byDepartment, byMonth);
    }
}
