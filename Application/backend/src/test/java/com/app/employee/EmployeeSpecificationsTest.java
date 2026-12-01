package com.app.employee;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmployeeSpecificationsTest {
    @Test
    void escapesLikeWildcardsSoSearchIsLiteral() {
        assertThat(EmployeeSpecifications.escapeLike("50%_off!")).isEqualTo("50!%!_off!!");
        assertThat(EmployeeSpecifications.escapeLike("plain text")).isEqualTo("plain text");
    }
}
