package com.example.financial_api.account;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

import com.example.financial_api.exception.BusinessRuleException;
import com.example.financial_api.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Many accounts can belong to one user. LAZY = only loaded when someone asks for it.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(nullable = false, length = 100)
    private String name;

    // Money is ALWAYS BigDecimal. double/float cannot represent 0.10 exactly.
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Account() {
        // required by JPA
    }

    public Account(User owner, String name) {
        this.owner = owner;
        this.name = name;
        this.balance = BigDecimal.ZERO.setScale(2);
        this.createdAt = Instant.now();
    }

    // The rules about the balance live HERE, in the entity, so no code path can break them
    public void deposit(BigDecimal amount) {
        requirePositive(amount);
        this.balance = balance.add(amount);
    }

    public void withdraw(BigDecimal amount) {
        requirePositive(amount);

        if (balance.compareTo(amount) < 0) {
            throw new BusinessRuleException(
                    "INSUFFICIENT_FUNDS", "Insufficient funds: balance is " + balance + ", requested " + amount);
        }
        this.balance = balance.subtract(amount);
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleException("INVALID_AMOUNT", "The amount must be greater than zero");
        }
    }

    public Long getId() {
        return id;
    }

    public User getOwner() {
        return owner;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getBalance() {
        return balance.setScale(2, RoundingMode.HALF_UP);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
