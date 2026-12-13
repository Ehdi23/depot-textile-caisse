package com.depottextile.caisse.i18n;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.MissingResourceException;
import org.junit.jupiter.api.Test;

class TextsTest {

    @Test
    void aTextIsReadInFrenchWithItsAccentsAndItsValues() {
        assertThat(Texts.get("home.welcome", "Amina")).isEqualTo("Bonjour Amina");
        assertThat(Texts.get("home.role", "CASHIER")).isEqualTo("Rôle : CASHIER");
        assertThat(Texts.get("error.server.unreachable")).contains("qu'il est allumé");
    }

    @Test
    void anUnknownTextIsAMistakeOfTheCodeNotAnEmptyLabel() {
        assertThatThrownBy(() -> Texts.get("no.such.text")).isInstanceOf(MissingResourceException.class);
    }
}
