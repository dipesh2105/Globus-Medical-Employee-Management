package com.app.employee;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class EmployeeRequestValidationTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "555-0101", "+1 (555) 010-1234", "+44 20 7946 0958", "5550101"})
    void acceptsValidOrMissingPhoneNumbers(String phone) {
        assertThat(violationsFor(phone, "avery.chen@example.com")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "555-01", "call me", "555.0101", "++15550101", "1234567890123456"})
    void rejectsInvalidPhoneNumbers(String phone) {
        assertThat(violationsFor(phone, "avery.chen@example.com"))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("phone");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-an-email", "avery@", "@example.com"})
    void rejectsInvalidEmails(String email) {
        assertThat(violationsFor(null, email))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("email");
    }

    private Set<ConstraintViolation<EmployeeRequest>> violationsFor(String phone, String email) {
        return validator.validate(new EmployeeRequest("Avery Chen", "Engineering", email, phone, EmployeeStatus.ACTIVE));
    }
}
