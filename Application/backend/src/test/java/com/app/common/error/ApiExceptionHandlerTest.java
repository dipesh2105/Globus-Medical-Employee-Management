package com.app.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void unknownUrlIs404NotServerError() {
        var response = handler.handleUnexpected(new NoResourceFoundException(HttpMethod.valueOf("GET"), "api/nope"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo(error("NOT_FOUND", "Not Found"));
    }

    @Test
    void wrongMethodIs405() {
        var response = handler.handleUnexpected(new HttpRequestMethodNotSupportedException("PATCH"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    @Test
    void wrongContentTypeIs415() {
        var response = handler.handleUnexpected(
                new HttpMediaTypeNotSupportedException("Content type 'text/plain' not supported"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void realFailuresStay500() {
        var response = handler.handleUnexpected(new IllegalStateException("boom"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isEqualTo(error("INTERNAL_ERROR", "An unexpected error occurred"));
    }

    private static ApiErrorResponse error(String code, String message) {
        return new ApiErrorResponse(new ApiError(code, message, null));
    }
}
