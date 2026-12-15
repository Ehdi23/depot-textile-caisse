package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.Test;

class HouseBarcodeTest {

    @Test
    void aHouseCodeStartsWithTwoAndEndsWithTheCheckDigitAScannerExpects() {
        assertThat(HouseBarcode.next(() -> 0)).isEqualTo("2000000000008");
        Iterator<Integer> digits = List.of(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1).iterator();
        assertThat(HouseBarcode.next(digits::next)).isEqualTo("2000000000015");
        assertThat(HouseBarcode.next(() -> 9)).isEqualTo("2999999999991");
    }

    @Test
    void theCheckDigitIsZeroWhenTheWeightedSumIsAMultipleOfTen() {
        Iterator<Integer> digits = List.of(0, 0, 0, 0, 0, 0, 0, 0, 0, 8, 0).iterator();
        assertThat(HouseBarcode.next(digits::next)).isEqualTo("2000000000800");
    }

    @Test
    void aCodeDrawnAtRandomIsAHouseCodeAndTwoDrawsDiffer() {
        String drawn = HouseBarcode.drawn();

        assertThat(drawn).hasSize(13).startsWith("2").containsOnlyDigits();
        assertThat(drawn).isNotEqualTo("2000000000008").isNotEqualTo(HouseBarcode.drawn());
    }
}
