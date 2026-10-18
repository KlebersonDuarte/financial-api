package com.example.financial_api.investment.dto;

import java.math.BigDecimal;

public record PositionResponse(
        String symbol,
        String name,
        long quantity,
        BigDecimal averagePrice,
        BigDecimal currentPrice,
        BigDecimal marketValue,
        BigDecimal cost,
        BigDecimal profitLoss,
        BigDecimal profitLossPercent) {
}
