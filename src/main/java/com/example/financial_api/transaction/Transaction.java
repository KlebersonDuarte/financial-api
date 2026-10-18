package com.example.financial_api.transaction;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.financial_api.account.Account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

// One line of the account statement. Never updated or deleted: the history only grows.
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    // Always positive: the type says whether it is money in or out
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    // The balance right after this transaction, so the statement is easy to audit
    @Column(name = "balance_after", nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(length = 200)
    private String description;

    @Column(name = "asset_symbol", length = 20)
    private String assetSymbol;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Transaction() {
        // required by JPA
    }

    public Transaction(Account account, TransactionType type, BigDecimal amount, BigDecimal balanceAfter,
            String description, String assetSymbol) {
        this.account = account;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.description = description;
        this.assetSymbol = assetSymbol;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public String getDescription() {
        return description;
    }

    public String getAssetSymbol() {
        return assetSymbol;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
