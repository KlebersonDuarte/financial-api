package com.example.financial_api.investment;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.financial_api.account.Account;
import com.example.financial_api.asset.Asset;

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

// A buy or sell that was executed. Orders are always executed immediately at the asset's
// current price (a "market order"), and they are never changed afterwards.
@Entity
@Table(name = "orders") // "order" is a reserved word in SQL
public class InvestmentOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id")
    private Asset asset;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderType type;

    @Column(nullable = false)
    private long quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal total;

    // Only for SELL orders: how much was gained (or lost) compared to the average price paid
    @Column(name = "realized_profit", precision = 19, scale = 2)
    private BigDecimal realizedProfit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected InvestmentOrder() {
        // required by JPA
    }

    public InvestmentOrder(Account account, Asset asset, OrderType type, long quantity, BigDecimal unitPrice,
            BigDecimal total, BigDecimal realizedProfit) {
        this.account = account;
        this.asset = asset;
        this.type = type;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.total = total;
        this.realizedProfit = realizedProfit;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Asset getAsset() {
        return asset;
    }

    public OrderType getType() {
        return type;
    }

    public long getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getRealizedProfit() {
        return realizedProfit;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
