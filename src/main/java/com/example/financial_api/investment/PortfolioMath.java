package com.example.financial_api.investment;

import java.math.BigDecimal;
import java.math.RoundingMode;

// All the money arithmetic of investments, in one place, with NO Spring and NO database.
// A class like this is trivial to test: numbers in, numbers out.
//
// Scales: money (totals, profit) uses 2 decimal places; the average price uses 4, because
// the average of 35.00 and 40.00 weighted by quantities is rarely a round number.
public final class PortfolioMath {

    private static final int MONEY_SCALE = 2;
    private static final int PRICE_SCALE = 4;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private PortfolioMath() {
    }

    // unitPrice * quantity, rounded to cents
    public static BigDecimal total(BigDecimal unitPrice, long quantity) {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    // The new average price after buying more shares:
    //   (currentQty * currentAvg + buyQty * buyPrice) / (currentQty + buyQty)
    // Example: 10 shares at 35.00, buy 10 more at 40.00  ->  (350 + 400) / 20 = 37.5000
    public static BigDecimal newAveragePrice(long currentQty, BigDecimal currentAvg, long buyQty, BigDecimal buyPrice) {
        if (currentQty == 0) {
            return buyPrice.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
        }

        BigDecimal currentCost = currentAvg.multiply(BigDecimal.valueOf(currentQty));
        BigDecimal buyCost = buyPrice.multiply(BigDecimal.valueOf(buyQty));

        return currentCost.add(buyCost).divide(BigDecimal.valueOf(currentQty + buyQty), PRICE_SCALE, RoundingMode.HALF_UP);
    }

    // value - cost (negative = loss)
    public static BigDecimal profit(BigDecimal value, BigDecimal cost) {
        return value.subtract(cost).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    // profit as a percentage of the cost, with 2 decimal places. A zero cost gives 0 (no division by zero).
    public static BigDecimal percent(BigDecimal profit, BigDecimal cost) {
        if (cost.signum() == 0) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE);
        }
        return profit.multiply(HUNDRED).divide(cost, MONEY_SCALE, RoundingMode.HALF_UP);
    }
}
