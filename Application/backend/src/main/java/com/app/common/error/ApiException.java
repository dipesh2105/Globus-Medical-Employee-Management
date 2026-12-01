package com.app.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;

public class ApiException extends RuntimeException {
    private final String code;
    @NonNull
    private final HttpStatus status;

    public ApiException(String code, String message, @NonNull HttpStatus status) {
        super(message);
        this.code = code;
        this.status = status;
    }

    public String getCode() {
        return code;
    }

    @NonNull
    public HttpStatus getStatus() {
        return status;
    }
}
