package com.example.financial_api.exception;

import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends ApiException {

    // Same message for "unknown email" and "wrong password": never reveal which one it was
    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
    }
}
