package com.example.financial_api.investment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PortfolioMathTest {
    @Test
    void totalIsUnitPriceTimesQuantityRoundedToCents() {
        assertThat(PortfolioMath.total(new BigDecimal("35.00"), 10)).isEqualByComparingTo("350.00");
        assertThat(PortfolioMath.total(new BigDecimal("33.33"), 3)).isEqualByComparingTo("99.99");
    }

    @Test
    void firstBuyAveragePriceIsThePricePaid() {
        BigDecimal average = PortfolioMath.newAveragePrice(0, BigDecimal.ZERO, 10, new BigDecimal("35.00"));

        assertThat(average).isEqualByComparingTo("35.0000");
    }

    @Test
    void averagePriceIsWeightedByQuantity() {
        assertThat(PortfolioMath.newAveragePrice(10, new BigDecimal("35.0000"), 10, new BigDecimal("40.00")))
                .isEqualByComparingTo("37.5000");

        assertThat(PortfolioMath.newAveragePrice(10, new BigDecimal("35.0000"), 5, new BigDecimal("40.00")))
                .isEqualByComparingTo("36.6667");
    }

    @Test
    void profitCanBeNegative() {
        assertThat(PortfolioMath.profit(new BigDecimal("400.00"), new BigDecimal("350.00"))).isEqualByComparingTo("50.00");
        assertThat(PortfolioMath.profit(new BigDecimal("300.00"), new BigDecimal("350.00"))).isEqualByComparingTo("-50.00");
    }

    @Test
    void percentIsProfitOverCost() {
        assertThat(PortfolioMath.percent(new BigDecimal("50.00"), new BigDecimal("350.00"))).isEqualByComparingTo("14.29");
        assertThat(PortfolioMath.percent(new BigDecimal("-50.00"), new BigDecimal("350.00"))).isEqualByComparingTo("-14.29");
    }

    @Test
    void percentOfZeroCostIsZeroInsteadOfADivisionByZero() {
        assertThat(PortfolioMath.percent(BigDecimal.TEN, BigDecimal.ZERO)).isEqualByComparingTo("0.00");
    }
}
