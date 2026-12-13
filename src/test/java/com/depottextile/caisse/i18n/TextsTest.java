package com.depottextile.caisse.i18n;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.MissingResourceException;
import org.junit.jupiter.api.Test;

class TextsTest {

    @Test
    void aTextIsReadInFrenchWithItsAccentsAndItsValues() {
        assertThat(Texts.get("register.cashier", "Amina")).isEqualTo("Caissier : Amina");
        assertThat(Texts.get("register.log-out")).isEqualTo("Se déconnecter");
        assertThat(Texts.get("error.server.unreachable")).contains("qu'il est allumé");
    }

    @Test
    void anUnknownTextIsAMistakeOfTheCodeNotAnEmptyLabel() {
        assertThatThrownBy(() -> Texts.get("no.such.text")).isInstanceOf(MissingResourceException.class);
    }
}
