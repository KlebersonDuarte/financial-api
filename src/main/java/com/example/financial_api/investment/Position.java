package com.example.financial_api.investment;

import java.math.BigDecimal;

import com.example.financial_api.account.Account;
import com.example.financial_api.asset.Asset;
import com.example.financial_api.exception.BusinessRuleException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// What an account currently holds of one asset: "10 shares of PETR4 bought at an average of 35.00".
// There is at most ONE row per (account, asset); a position that reaches zero is deleted.
@Entity
@Table(name = "positions", uniqueConstraints = @UniqueConstraint(columnNames = { "account_id", "asset_id" }))
public class Position {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id")
    private Asset asset;

    @Column(nullable = false)
    private long quantity;

    @Column(name = "average_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal averagePrice;

    protected Position() {
        // required by JPA
    }

    public Position(Account account, Asset asset) {
        this.account = account;
        this.asset = asset;
        this.quantity = 0;
        this.averagePrice = BigDecimal.ZERO.setScale(4);
    }

    public void addShares(long amount, BigDecimal unitPrice) {
        this.averagePrice = PortfolioMath.newAveragePrice(quantity, averagePrice, amount, unitPrice);
        this.quantity += amount;
    }

    // Selling does not change the average price: it only reduces how many shares remain
    public void removeShares(long amount) {
        if (amount > quantity) {
            throw new BusinessRuleException(
                    "INSUFFICIENT_POSITION", "You own " + quantity + " shares, tried to sell " + amount);
        }
        this.quantity -= amount;
    }

    public Long getId() {
        return id;
    }

    public Asset getAsset() {
        return asset;
    }

    public long getQuantity() {
        return quantity;
    }

    public BigDecimal getAveragePrice() {
        return averagePrice;
    }
}
