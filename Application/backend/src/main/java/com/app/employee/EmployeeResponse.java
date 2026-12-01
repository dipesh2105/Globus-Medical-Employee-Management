package com.app.employee;

import java.time.Instant;

public record EmployeeResponse(
        Long id, String name, String department, String email, String phone, EmployeeStatus status,
        Instant createdAt) {
    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(employee.getId(), employee.getName(), employee.getDepartment(),
                employee.getEmail(), employee.getPhone(), employee.getStatus(), employee.getCreatedAt());
    }
}
