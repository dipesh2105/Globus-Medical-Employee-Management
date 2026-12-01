package com.app.employee;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum EmployeeStatus {
    ACTIVE("Active"),
    ON_LEAVE("On Leave"),
    INACTIVE("Inactive");

    private final String label;

    EmployeeStatus(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    @JsonCreator
    public static EmployeeStatus fromValue(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        for (EmployeeStatus status : values()) {
            if (status.name().equals(normalized) || status.label.toUpperCase(Locale.ROOT).replace(' ', '_').equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported employee status: " + value);
    }
}
