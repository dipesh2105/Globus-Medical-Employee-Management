package com.app.employee;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmployeeRequest(
        @NotBlank(message = "Name is required") @Size(max = 160) String name,
        @NotBlank(message = "Department is required") @Size(max = 120) String department,
        @NotBlank(message = "Email is required") @Email(message = "Email must be a valid address") @Size(max = 254)
        String email,
        @Size(max = 32)
        @Pattern(regexp = PHONE_PATTERN,
                message = "Phone must be exactly 10 digits; spaces, dashes or parentheses are allowed")
        String phone,
        @NotNull(message = "Status is required") EmployeeStatus status) {

    /** Empty, or exactly 10 digits, optionally separated by spaces, dashes or parentheses. */
    public static final String PHONE_PATTERN = "^$|^[ ()-]*(?:\\d[ ()-]*){10}$";
}
