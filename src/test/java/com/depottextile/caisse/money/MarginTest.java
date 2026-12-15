package com.depottextile.caisse.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MarginTest {

    @Test
    void theMarginIsWhatIsLeftOfTheSalePriceAndItsShareOfThatPrice() {
        Margin margin = Margin.between(new BigDecimal("800.00"), new BigDecimal("1500.00"));

        assertThat(margin.amount()).isEqualByComparingTo("700.00");
        assertThat(margin.percent()).isEqualTo(47);
        assertThat(margin.isLoss()).isFalse();
        assertThat(margin.describe()).isEqualTo("700,00 DA · 47 %");
    }

    @Test
    void sellingUnderThePurchasePriceIsALoss() {
        Margin margin = Margin.between(new BigDecimal("1500.00"), new BigDecimal("1000.00"));

        assertThat(margin.amount()).isEqualByComparingTo("-500.00");
        assertThat(margin.percent()).isEqualTo(-50);
        assertThat(margin.isLoss()).isTrue();
    }

    @Test
    void sellingAtThePurchasePriceIsNoLoss() {
        assertThat(Margin.between(new BigDecimal("900.00"), new BigDecimal("900.00")).isLoss()).isFalse();
    }

    @Test
    void anArticleGivenAwayHasNoShareToCompute() {
        Margin margin = Margin.between(new BigDecimal("300.00"), BigDecimal.ZERO);

        assertThat(margin.percent()).isZero();
        assertThat(margin.isLoss()).isTrue();
    }

    @Test
    void theShareIsRoundedToTheNearestPercent() {
        assertThat(Margin.between(new BigDecimal("1.00"), new BigDecimal("3.00")).percent()).isEqualTo(67);
        assertThat(Margin.between(new BigDecimal("2.00"), new BigDecimal("3.00")).percent()).isEqualTo(33);
    }
}
