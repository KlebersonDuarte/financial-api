package com.example.financial_api.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.financial_api.transaction.Transaction;
import com.example.financial_api.transaction.TransactionType;

public record TransactionResponse(
        Long id,
        TransactionType type,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String description,
        String assetSymbol,
        Instant createdAt) {

    public static TransactionResponse from(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getBalanceAfter(),
                transaction.getDescription(),
                transaction.getAssetSymbol(),
                transaction.getCreatedAt());
    }
}
