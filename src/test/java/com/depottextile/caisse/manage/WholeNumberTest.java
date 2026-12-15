package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WholeNumberTest {

    @Test
    void digitsAreReadAsAQuantityWhateverTheSpacesAround() {
        assertThat(WholeNumber.parse(" 12 ")).hasValue(12);
        assertThat(WholeNumber.parse("0")).hasValue(0);
        assertThat(WholeNumber.parse("999999")).hasValue(999999);
    }

    @Test
    void anythingElseIsNotAQuantity() {
        assertThat(WholeNumber.parse("-1")).isEmpty();
        assertThat(WholeNumber.parse("1,5")).isEmpty();
        assertThat(WholeNumber.parse("douze")).isEmpty();
        assertThat(WholeNumber.parse("")).isEmpty();
        assertThat(WholeNumber.parse(null)).isEmpty();
        assertThat(WholeNumber.parse("1000000")).isEmpty();
    }

    @Test
    void nothingTypedCanStandForZeroWhereTheFieldIsOptional() {
        assertThat(WholeNumber.parseOrZero("  ")).hasValue(0);
        assertThat(WholeNumber.parseOrZero(null)).hasValue(0);
        assertThat(WholeNumber.parseOrZero("7")).hasValue(7);
        assertThat(WholeNumber.parseOrZero("x")).isEmpty();
    }
}
