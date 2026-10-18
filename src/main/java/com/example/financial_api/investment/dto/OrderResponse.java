package com.example.financial_api.investment.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.example.financial_api.investment.InvestmentOrder;
import com.example.financial_api.investment.OrderType;

public record OrderResponse(
        Long id,
        String symbol,
        OrderType type,
        long quantity,
        BigDecimal unitPrice,
        BigDecimal total,
        BigDecimal realizedProfit,
        BigDecimal balanceAfter,
        Instant createdAt) {

    public static OrderResponse from(InvestmentOrder order, BigDecimal balanceAfter) {
        return new OrderResponse(
                order.getId(),
                order.getAsset().getSymbol(),
                order.getType(),
                order.getQuantity(),
                order.getUnitPrice(),
                order.getTotal(),
                order.getRealizedProfit(),
                balanceAfter,
                order.getCreatedAt());
    }
}
