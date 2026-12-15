package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedCatalogApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KnownNamesTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final Named ZARA = new Named(UUID.randomUUID(), "Zara");
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");

    private final List<String> made = new ArrayList<>();
    private final List<String> told = new ArrayList<>();
    private final KnownNames names = new KnownNames(new UnusedCatalogApi() {
        @Override
        public List<Named> names(Session session, NameKind kind) {
            return kind == NameKind.BRAND ? List.of(ZARA) : List.of(HAUTS);
        }

        @Override
        public Named addName(Session session, NameKind kind, String name) {
            made.add(kind + " " + name);
            return new Named(UUID.randomUUID(), name);
        }
    }, SESSION);

    @Test
    void aNameReadIsFoundAgainWhateverItsCaseAndTheSpacesAround() {
        assertThat(names.read(NameKind.BRAND)).containsExactly(ZARA);

        assertThat(names.idOf(NameKind.BRAND, "  ZARA ")).isEqualTo(ZARA.id());
        assertThat(made).isEmpty();
    }

    @Test
    void aBrandAndACategoryOfTheSameNameAreTwoDifferentThings() {
        names.read(NameKind.CATEGORY);
        names.whenCreated((kind, named) -> told.add(kind + " " + named.name()));

        UUID brand = names.idOf(NameKind.BRAND, " Hauts ");

        assertThat(brand).isNotEqualTo(HAUTS.id()).isNotNull();
        assertThat(made).containsExactly("BRAND Hauts");
        assertThat(told).containsExactly("BRAND Hauts");
    }

    @Test
    void aNameCreatedIsNotCreatedAgain() {
        UUID first = names.idOf(NameKind.BRAND, "Kenza");

        assertThat(names.idOf(NameKind.BRAND, "KENZA")).isEqualTo(first);
        assertThat(made).containsExactly("BRAND Kenza");
    }

    @Test
    void nothingTypedIsNoName() {
        assertThat(names.idOrNothing(NameKind.CATEGORY, "  ")).isNull();
        assertThat(names.idOrNothing(NameKind.CATEGORY, "Robes")).isNotNull();
        assertThat(made).containsExactly("CATEGORY Robes");
    }
}
