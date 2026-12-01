package com.app.employee;

import java.time.Instant;

public record EmployeeFilter(
        String search, String department, EmployeeStatus status, Instant createdFrom, Instant createdBefore) {
}
