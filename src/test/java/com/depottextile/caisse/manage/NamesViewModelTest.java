package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedCatalogApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NamesViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");
    private static final Named ROBES = new Named(UUID.randomUUID(), "Robes");

    private final FakeCatalog catalog = new FakeCatalog();
    private final List<Runnable> waiting = new ArrayList<>();
    private final NamesViewModel model = new NamesViewModel(catalog, SESSION, NameKind.CATEGORY, Runnable::run,
            Runnable::run);

    @Test
    void loadingShowsTheNamesOfItsOwnKind() {
        catalog.names.addAll(List.of(HAUTS, ROBES));

        model.load();

        assertThat(catalog.kinds).containsExactly(NameKind.CATEGORY);
        assertThat(model.getNames()).containsExactly(HAUTS, ROBES);
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void addingANameCreatesItTrimmedSaysSoAndShowsTheListAgain() {
        model.add("  Vestes ");

        assertThat(catalog.done).containsExactly("add CATEGORY Vestes");
        assertThat(model.getNames()).extracting(Named::name).containsExactly("Vestes");
        assertThat(model.noticeProperty().get()).isEqualTo("« Vestes » est enregistré.");
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aNameLeftEmptyIsRefusedWithoutAskingTheServerEvenTwiceInARow() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));

        model.add("   ");
        model.rename(HAUTS, null);

        assertThat(catalog.done).isEmpty();
        assertThat(said).containsExactly("Le nom est obligatoire.", "", "Le nom est obligatoire.");
    }

    @Test
    void renamingKeepsTheIdentifierAndSendsTheNewNameTrimmed() {
        catalog.names.add(HAUTS);
        model.load();

        model.rename(HAUTS, " Chemises ");

        assertThat(catalog.done).containsExactly("rename CATEGORY " + HAUTS.id() + " Chemises");
        assertThat(model.getNames()).containsExactly(new Named(HAUTS.id(), "Chemises"));
        assertThat(model.noticeProperty().get()).isEqualTo("« Chemises » est enregistré.");
    }

    @Test
    void removingANameSaysSoAndShowsTheListAgain() {
        catalog.names.addAll(List.of(HAUTS, ROBES));
        model.load();

        model.remove(HAUTS);

        assertThat(catalog.done).containsExactly("remove CATEGORY " + HAUTS.id());
        assertThat(model.getNames()).containsExactly(ROBES);
        assertThat(model.noticeProperty().get()).isEqualTo("« Hauts » est supprimé.");
    }

    @Test
    void theSameNoticeIsSaidTwiceWhenTheSameThingIsDoneTwice() {
        List<String> said = new ArrayList<>();
        model.noticeProperty().addListener((property, before, now) -> said.add(now));

        model.add("Vestes");
        model.add("Vestes");

        assertThat(said).containsExactly("« Vestes » est enregistré.", "", "« Vestes » est enregistré.");
    }

    @Test
    void aRefusalOfTheServerIsSaidAndTheListStaysAsItWas() {
        catalog.names.add(HAUTS);
        model.load();
        catalog.refusal = "Cette catégorie est utilisée par des produits.";

        model.remove(HAUTS);

        assertThat(model.messageProperty().get()).isEqualTo("Cette catégorie est utilisée par des produits.");
        assertThat(model.getNames()).containsExactly(HAUTS);
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.noticeProperty().get()).isEmpty();
    }

    @Test
    void aSuccessAfterARefusalForgetsTheRefusal() {
        catalog.refusal = "Une catégorie porte déjà le nom « Hauts ».";
        model.add("Hauts");
        catalog.refusal = null;

        model.add("Robes");

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void theScreenIsBusyWhileTheServerWorksAndNothingElseStarts() {
        NamesViewModel slow = new NamesViewModel(catalog, SESSION, NameKind.BRAND, waiting::add, Runnable::run);

        slow.add("Zara");
        slow.add("Atlas");
        slow.load();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(slow.busyProperty().get()).isFalse();
        assertThat(catalog.done).containsExactly("add BRAND Zara");
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        NamesViewModel offScreen = new NamesViewModel(catalog, SESSION, NameKind.BRAND, Runnable::run,
                waiting::add);
        catalog.names.add(HAUTS);

        offScreen.load();

        assertThat(offScreen.getNames()).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.getNames()).containsExactly(HAUTS);
    }

    private static final class FakeCatalog extends UnusedCatalogApi {

        private final List<Named> names = new ArrayList<>();
        private final List<NameKind> kinds = new ArrayList<>();
        private final List<String> done = new ArrayList<>();
        private String refusal;

        @Override
        public List<Named> names(Session session, NameKind kind) {
            kinds.add(kind);
            return List.copyOf(names);
        }

        @Override
        public Named addName(Session session, NameKind kind, String name) {
            refuseIfAsked();
            done.add("add " + kind + " " + name);
            Named created = new Named(UUID.randomUUID(), name);
            names.add(created);
            return created;
        }

        @Override
        public Named rename(Session session, NameKind kind, Named renamed) {
            refuseIfAsked();
            done.add("rename " + kind + " " + renamed.id() + " " + renamed.name());
            names.replaceAll(known -> known.id().equals(renamed.id()) ? renamed : known);
            return renamed;
        }

        @Override
        public void removeName(Session session, NameKind kind, UUID id) {
            refuseIfAsked();
            done.add("remove " + kind + " " + id);
            names.removeIf(known -> known.id().equals(id));
        }

        private void refuseIfAsked() {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
        }
    }
}
