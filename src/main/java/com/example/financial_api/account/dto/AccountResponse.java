package com.example.financial_api.account.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.financial_api.account.Account;

public record AccountResponse(Long id, String name, BigDecimal balance, Instant createdAt) {

    public static AccountResponse from(Account account) {
        return new AccountResponse(account.getId(), account.getName(), account.getBalance(), account.getCreatedAt());
    }
}
