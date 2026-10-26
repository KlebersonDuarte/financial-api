package com.example.financial_api.investment;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PortfolioMath {
    private static final int MONEY_SCALE = 2;
    private static final int PRICE_SCALE = 4;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private PortfolioMath() {
    }

    public static BigDecimal total(BigDecimal unitPrice, long quantity) {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal newAveragePrice(long currentQty, BigDecimal currentAvg, long buyQty, BigDecimal buyPrice) {
        if (currentQty == 0) {
            return buyPrice.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal currentCost = currentAvg.multiply(BigDecimal.valueOf(currentQty));
        BigDecimal buyCost = buyPrice.multiply(BigDecimal.valueOf(buyQty));

        return currentCost.add(buyCost).divide(BigDecimal.valueOf(currentQty + buyQty), PRICE_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal profit(BigDecimal value, BigDecimal cost) {
        return value.subtract(cost).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal percent(BigDecimal profit, BigDecimal cost) {
        if (cost.signum() == 0) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE);
        }
        return profit.multiply(HUNDRED).divide(cost, MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
