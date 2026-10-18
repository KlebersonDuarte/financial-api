package com.example.financial_api.exception;

import org.springframework.http.HttpStatus;

// An error raised on purpose. It carries the HTTP status and a stable, machine-readable
// code (INSUFFICIENT_FUNDS), so clients never have to parse the human message.
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
