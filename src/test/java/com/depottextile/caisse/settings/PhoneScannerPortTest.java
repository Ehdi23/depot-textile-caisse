package com.depottextile.caisse.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneScannerPortTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void withoutAPortThePhoneScannerIsOff(String configured) {
        assertThat(PhoneScannerPort.from(configured)).isEmpty();
    }

    @Test
    void theConfiguredPortIsUsedWithoutItsSpaces() {
        assertThat(PhoneScannerPort.from(" 18777 ")).hasValue(18777);
        assertThat(PhoneScannerPort.from("1024")).hasValue(1024);
        assertThat(PhoneScannerPort.from("65535")).hasValue(65535);
    }

    @ParameterizedTest
    @ValueSource(strings = {"oui", "0", "-1", "1023", "65536", "99999999999"})
    void aPortThatCannotBeOneStopsTheStartInsteadOfLeavingTheScannerSilentlyOff(String configured) {
        assertThatThrownBy(() -> PhoneScannerPort.from(configured)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("depot.phone-scanner");
    }
}
