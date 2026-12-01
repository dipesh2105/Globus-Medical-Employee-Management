package com.app.employee;

import java.util.Objects;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

@Validated
@RestController
@RequestMapping("/api/employees")
public class EmployeeController {
    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "name", "department", "email", "status", "createdAt");
    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    public EmployeePageResponse list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "name,asc") @NonNull String sort,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String status) {
        EmployeeStatus employeeStatus = status == null || status.isBlank() ? null : EmployeeStatus.fromValue(status);
        return EmployeePageResponse.from(employeeService.findEmployees(
                search, department, employeeStatus, pageRequest(page, size, sort)));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponse create(@Valid @RequestBody EmployeeRequest request) {
        return employeeService.create(request);
    }

    @PutMapping("/{id}")
    public EmployeeResponse update(
            @PathVariable @Positive @NonNull Long id, @Valid @RequestBody EmployeeRequest request) {
        return employeeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public EmployeeDeleteResponse delete(@PathVariable @Positive @NonNull Long id) {
        return employeeService.softDelete(id);
    }

    @NonNull
    public static Pageable pageRequest(int page, int size, @NonNull String sort) {
        String[] parts = sort.split(",", -1);
        String field = parts[0].trim();
        if (parts.length > 2 || !SORTABLE_FIELDS.contains(field)) {
            throw new IllegalArgumentException("Unsupported sort field");
        }
        Sort.Direction direction = parts.length == 1
                ? Sort.Direction.ASC
            : Sort.Direction.fromString(Objects.requireNonNull(
                Objects.requireNonNull(parts[1]).trim()));
        return PageRequest.of(page, size, Sort.by(direction, field));
    }
}
