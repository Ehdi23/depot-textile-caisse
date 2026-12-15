package com.depottextile.caisse.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class MoneyTest {

    @Test
    void anAmountIsTypedWithACommaOrADotAndWithOrWithoutSpaces() {
        assertThat(Money.parse("5000")).contains(new BigDecimal("5000"));
        assertThat(Money.parse("5000,50")).contains(new BigDecimal("5000.50"));
        assertThat(Money.parse("5000.5")).contains(new BigDecimal("5000.5"));
        assertThat(Money.parse(" 5 000,00 ")).contains(new BigDecimal("5000.00"));
        assertThat(Money.parse("0")).contains(BigDecimal.ZERO);
        assertThat(Money.parse("9999999999,99")).contains(new BigDecimal("9999999999.99"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "abc", "-5", "5,", ",5", "5,123", "1e3", "5 000 DA", "12345678901", "5,5,5"})
    void whatIsNotAnAmountTheServerWouldAcceptIsRefusedBeforeBeingSent(String typed) {
        assertThat(Money.parse(typed)).isEmpty();
    }

    @Test
    void aFieldLeftEmptyIsNothingAndAnythingElseIsReadAsAnAmount() {
        assertThat(Money.parseOrNothing(null)).contains(BigDecimal.ZERO);
        assertThat(Money.parseOrNothing("  ")).contains(BigDecimal.ZERO);
        assertThat(Money.parseOrNothing("1 500,50")).contains(new BigDecimal("1500.50"));
        assertThat(Money.parseOrNothing("abc")).isEmpty();
    }

    @Test
    void anAmountIsShownTheFrenchWayInDinars() {
        assertThat(Money.format(new BigDecimal("5000"))).isEqualTo("5 000,00 DA");
        assertThat(Money.format(new BigDecimal("1234567.5"))).isEqualTo("1 234 567,50 DA");
        assertThat(Money.format(new BigDecimal("0.00"))).isEqualTo("0,00 DA");
    }

    @Test
    void anAmountIsPutBackInAFieldTheWayItIsTypedWithoutTheCurrency() {
        assertThat(Money.typed(new BigDecimal("1800.5"))).isEqualTo("1 800,50");
        assertThat(Money.parse(Money.typed(new BigDecimal("1800.50")))).hasValue(new BigDecimal("1800.50"));
    }
}
