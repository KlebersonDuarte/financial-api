package com.example.financial_api.investment.dto;

import java.math.BigDecimal;
import java.util.List;

public record PortfolioResponse(
        Long accountId,
        BigDecimal cashBalance,
        BigDecimal investedCost,
        BigDecimal marketValue,
        BigDecimal totalEquity,
        BigDecimal profitLoss,
        BigDecimal profitLossPercent,
        List<PositionResponse> positions) {
}
