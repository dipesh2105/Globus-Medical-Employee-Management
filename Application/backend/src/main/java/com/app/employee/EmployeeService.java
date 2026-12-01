package com.app.employee;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.common.error.ApiException;

@Service
public class EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;

    public EmployeeService(EmployeeRepository employeeRepository, DepartmentRepository departmentRepository) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
        public Page<Employee> findEmployees(
            String search, String department, EmployeeStatus status, @NonNull Pageable pageable) {
        return employeeRepository.findAll(
                EmployeeSpecifications.matching(new EmployeeFilter(search, department, status, null, null)),
                pageable);
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        if (employeeRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())) {
            throw new ApiException("EMAIL_EXISTS", "An employee with this email already exists", HttpStatus.CONFLICT);
        }
        Employee employee = new Employee(
                request.name().trim(),
                resolveDepartment(request.department()),
                request.email().trim(),
                normalizePhone(request.phone()),
                request.status());
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeResponse update(@NonNull Long id, EmployeeRequest request) {
        Employee employee = findActiveById(id);
        if (employeeRepository.existsByEmailIgnoreCaseAndDeletedAtIsNullAndIdNot(request.email(), id)) {
            throw new ApiException("EMAIL_EXISTS", "An employee with this email already exists", HttpStatus.CONFLICT);
        }
        employee.setName(request.name().trim());
        employee.setDepartment(resolveDepartment(request.department()));
        employee.setEmail(request.email().trim());
        employee.setPhone(normalizePhone(request.phone()));
        employee.setStatus(request.status());
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeDeleteResponse softDelete(@NonNull Long id) {
        Employee employee = findActiveById(id);
        employee.setDeletedAt(Instant.now());
        employeeRepository.save(employee);
        return new EmployeeDeleteResponse(id, true);
    }

    @Transactional(readOnly = true)
    public Employee findActiveById(@NonNull Long id) {
        return employeeRepository.findById(id)
                .filter(employee -> employee.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException("EMPLOYEE_NOT_FOUND", "Employee not found", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<Employee> findForReport(EmployeeFilter filter) {
        Specification<Employee> specification = EmployeeSpecifications.matching(filter);
        return employeeRepository.findAll(specification, Sort.by(Sort.Direction.ASC, "name"));
    }

    /**
     * Returns the canonical department name, creating the department row first when it is new
     * so the employees.department foreign key is always satisfied.
     */
    private String resolveDepartment(String department) {
        String name = department.trim();
        return departmentRepository.findFirstByNameIgnoreCase(name)
                .map(existing -> existing.getName())
                .orElseGet(() -> departmentRepository.saveAndFlush(new Department(name)).getName());
    }

    /** Stores phones as their 10 digits only, so "(555) 010-1234" and "555-010-1234" are saved the same way. */
    private String normalizePhone(String phone) {
        return phone == null || phone.isBlank() ? null : phone.replaceAll("\\D", "");
    }
}
