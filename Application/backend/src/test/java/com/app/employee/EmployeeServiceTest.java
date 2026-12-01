package com.app.employee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.app.common.error.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {
    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @InjectMocks
    private EmployeeService employeeService;

    @Test
        @SuppressWarnings("null")
    void createsEmployeeWithTrimmedFields() {
        EmployeeRequest request = new EmployeeRequest(
                " Avery Chen ", " Engineering ", " avery.chen@example.com ", " (555) 010-0101 ", EmployeeStatus.ACTIVE);
        when(employeeRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())).thenReturn(false);
        when(departmentRepository.findFirstByNameIgnoreCase("Engineering")).thenReturn(Optional.of(new Department("Engineering")));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeResponse created = employeeService.create(request);

        assertThat(created.name()).isEqualTo("Avery Chen");
        assertThat(created.department()).isEqualTo("Engineering");
        assertThat(created.email()).isEqualTo("avery.chen@example.com");
        assertThat(created.phone()).isEqualTo("5550100101");
    }

    @Test
        @SuppressWarnings("null")
    void rejectsDuplicateEmailWithoutSaving() {
        EmployeeRequest request = new EmployeeRequest(
                "Avery Chen", "Engineering", "avery.chen@example.com", null, EmployeeStatus.ACTIVE);
        when(employeeRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())).thenReturn(true);

        assertThatThrownBy(() -> employeeService.create(request))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.CONFLICT));
        verify(employeeRepository, never()).save(any(Employee.class));
    }

    @Test
    void softDeleteMarksRecordDeletedAndReturnsContract() {
        Employee employee = new Employee(
                "Avery Chen", "Engineering", "avery.chen@example.com", null, EmployeeStatus.ACTIVE);
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(employee));
        when(employeeRepository.save(employee)).thenReturn(employee);

        EmployeeDeleteResponse response = employeeService.softDelete(7L);

        assertThat(response).isEqualTo(new EmployeeDeleteResponse(7L, true));
        assertThat(employee.getDeletedAt()).isNotNull();
    }

    @Test
    void doesNotAllowUpdatingSoftDeletedRecord() {
        Employee employee = new Employee(
                "Avery Chen", "Engineering", "avery.chen@example.com", null, EmployeeStatus.ACTIVE);
        employee.setDeletedAt(java.time.Instant.now());
        when(employeeRepository.findById(7L)).thenReturn(Optional.of(employee));

        assertThatThrownBy(() -> employeeService.findActiveById(7L))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @SuppressWarnings("null")
    void createsMissingDepartmentBeforeSavingEmployee() {
        EmployeeRequest request = new EmployeeRequest(
                "Avery Chen", " Research ", "avery.chen@example.com", null, EmployeeStatus.ACTIVE);
        when(employeeRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())).thenReturn(false);
        when(departmentRepository.findFirstByNameIgnoreCase("Research")).thenReturn(Optional.empty());
        when(departmentRepository.saveAndFlush(any(Department.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeResponse created = employeeService.create(request);

        verify(departmentRepository).saveAndFlush(any(Department.class));
        assertThat(created.department()).isEqualTo("Research");
    }

    @Test
    @SuppressWarnings("null")
    void reusesCanonicalDepartmentNameWithoutCreatingDuplicate() {
        EmployeeRequest request = new EmployeeRequest(
                "Avery Chen", "engineering", "avery.chen@example.com", null, EmployeeStatus.ACTIVE);
        when(employeeRepository.existsByEmailIgnoreCaseAndDeletedAtIsNull(request.email())).thenReturn(false);
        // The case-insensitive lookup returns the stored "Engineering" row for "engineering".
        when(departmentRepository.findFirstByNameIgnoreCase("engineering")).thenReturn(Optional.of(new Department("Engineering")));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeResponse created = employeeService.create(request);

        verify(departmentRepository, never()).saveAndFlush(any(Department.class));
        assertThat(created.department()).isEqualTo("Engineering");
    }
}
