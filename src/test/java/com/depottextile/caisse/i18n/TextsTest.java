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
    void theTextsOnlyTheHeldSalesPanelShowsExist() {
        assertThat(Texts.get("held.label")).isEqualTo("Nom du client (facultatif)");
        assertThat(Texts.get("held.hold")).isEqualTo("Mettre en attente");
        assertThat(Texts.get("held.resume")).isEqualTo("Reprendre la vente choisie");
    }

    @Test
    void theTextsOnlyThePhoneLinkWindowShowsExist() {
        assertThat(Texts.get("scanner.link.open")).isEqualTo("Scanner avec un téléphone");
        assertThat(Texts.get("scanner.link.title")).isEqualTo("Relier un téléphone");
        assertThat(Texts.get("scanner.link.steps")).contains("Wi-Fi de la boutique")
                .contains("« Continuer vers le site »");
        assertThat(Texts.get("scanner.no-network")).contains("aucun réseau local");
    }

    @Test
    void anUnknownTextIsAMistakeOfTheCodeNotAnEmptyLabel() {
        assertThatThrownBy(() -> Texts.get("no.such.text")).isInstanceOf(MissingResourceException.class);
    }
}
