package com.depottextile.caisse.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Margin(BigDecimal amount, int percent) {

    private static final BigDecimal WHOLE = BigDecimal.valueOf(100);

    public static Margin between(BigDecimal purchasePrice, BigDecimal salePrice) {
        BigDecimal amount = salePrice.subtract(purchasePrice);
        int share = salePrice.signum() == 0 ? 0
                : amount.multiply(WHOLE).divide(salePrice, 0, RoundingMode.HALF_UP).intValue();
        return new Margin(amount, share);
    }

    public boolean isLoss() {
        return amount.signum() < 0;
    }

    public String describe() {
        return Money.format(amount) + " · " + percent + " %";
    }
}
