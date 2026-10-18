package com.example.financial_api.exception;

import org.springframework.http.HttpStatus;

// The request is well formed, but the business rules do not allow it
// (for example: withdrawing more than the balance). 422 Unprocessable Entity.
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String code, String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
    }
}
