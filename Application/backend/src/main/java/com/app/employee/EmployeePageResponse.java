package com.app.employee;

import java.util.List;
import org.springframework.data.domain.Page;

public record EmployeePageResponse(
        List<EmployeeResponse> items, int page, int size, long totalElements) {
    public static EmployeePageResponse from(Page<Employee> employeePage) {
        return new EmployeePageResponse(
                employeePage.getContent().stream().map(EmployeeResponse::from).toList(),
                employeePage.getNumber(),
                employeePage.getSize(),
                employeePage.getTotalElements());
    }
}
