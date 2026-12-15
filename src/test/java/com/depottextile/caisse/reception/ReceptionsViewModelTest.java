package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.NewReception;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionSummary;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedReceptionApi;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReceptionsViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID STORE = UUID.randomUUID();
    private static final ReceptionSummary CONTAINER = new ReceptionSummary(UUID.randomUUID(), "Conteneur du 15/12",
            "DRAFT", Instant.parse("2026-12-15T08:05:00Z"), 3, 108);

    private final List<ReceptionSummary> known = new ArrayList<>();
    private final List<NewReception> created = new ArrayList<>();
    private final List<UUID> stores = new ArrayList<>();
    private final List<UUID> opened = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private String refusal;
    private final UnusedReceptionApi api = new UnusedReceptionApi() {
        @Override
        public List<ReceptionSummary> drafts(Session session, UUID storeId) {
            refuseIfAsked();
            stores.add(storeId);
            return List.copyOf(known);
        }

        @Override
        public Reception create(Session session, NewReception asked) {
            refuseIfAsked();
            created.add(asked);
            return new Reception(UUID.randomUUID(), asked.storeId(), asked.label(), "DRAFT", false, null, List.of());
        }
    };
    private final ReceptionsViewModel model = new ReceptionsViewModel(api, SESSION, STORE, Runnable::run,
            Runnable::run);

    private void refuseIfAsked() {
        if (refusal != null) {
            throw new ApiException(refusal);
        }
    }

    @Test
    void loadingShowsTheReceptionsStillOpenInTheStoreOfTheRegister() {
        known.add(CONTAINER);

        model.load();

        assertThat(stores).containsExactly(STORE);
        assertThat(model.getReceptions()).containsExactly(CONTAINER);
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aNewReceptionIsCreatedWithItsNameTrimmedAndOpened() {
        model.whenOpened(opened::add);

        model.create("  Conteneur du 15/12 ");

        assertThat(created).hasSize(1);
        assertThat(created.get(0).storeId()).isEqualTo(STORE);
        assertThat(created.get(0).label()).isEqualTo("Conteneur du 15/12");
        assertThat(created.get(0).requestId()).isNotNull();
        assertThat(opened).hasSize(1);
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void choosingAReceptionOfTheListOpensIt() {
        model.whenOpened(opened::add);

        model.open(CONTAINER.id());

        assertThat(opened).containsExactly(CONTAINER.id());
    }

    @Test
    void aReceptionWithoutNameIsRefusedEvenTwiceInARow() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));

        model.create("  ");
        model.create(null);

        assertThat(created).isEmpty();
        assertThat(said).containsExactly("Donnez un nom à l'arrivage.", "", "Donnez un nom à l'arrivage.");
    }

    @Test
    void eachReceptionCreatedCarriesItsOwnRequestIdentifier() {
        model.create("Conteneur");
        refusal = "Le serveur de la boutique ne répond pas.";
        model.create("Autre");
        refusal = null;
        model.create("Autre");
        model.create("Troisième");

        assertThat(created).hasSize(3);
        assertThat(created.get(0).requestId()).isNotEqualTo(created.get(1).requestId());
        assertThat(created.get(1).requestId()).isNotEqualTo(created.get(2).requestId());
    }

    @Test
    void aRefusalIsSaidAndForgottenAtTheNextSuccess() {
        model.whenOpened(opened::add);
        refusal = "Accès refusé.";

        model.create("Conteneur");
        model.load();

        assertThat(model.messageProperty().get()).isEqualTo("Accès refusé.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(opened).isEmpty();

        refusal = null;
        model.load();

        assertThat(model.messageProperty().get()).isEmpty();

        refusal = "Accès refusé.";
        model.create("Conteneur");
        refusal = null;
        model.create("Conteneur");

        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(opened).hasSize(1);
    }

    @Test
    void nothingIsCreatedWhileTheListIsBeingRead() {
        ReceptionsViewModel slow = new ReceptionsViewModel(api, SESSION, STORE, waiting::add, Runnable::run);

        slow.load();
        slow.create("Conteneur");

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
    }

    @Test
    void aSecondClickWhileTheServerWorksCreatesNothingMore() {
        ReceptionsViewModel slow = new ReceptionsViewModel(api, SESSION, STORE, waiting::add, Runnable::run);

        slow.create("Conteneur");
        slow.create("Conteneur");
        slow.load();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(created).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        ReceptionsViewModel offScreen = new ReceptionsViewModel(api, SESSION, STORE, Runnable::run, waiting::add);
        known.add(CONTAINER);

        offScreen.load();

        assertThat(offScreen.getReceptions()).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.getReceptions()).containsExactly(CONTAINER);
    }

    @Test
    void aReceptionIsDescribedByItsDayItsLinesAndItsPieces() {
        assertThat(ReceptionsViewModel.describe(CONTAINER))
                .isEqualTo("Ouvert le 15/12 à 09:05 · 3 lignes · 108 pièces");
        assertThat(ReceptionsViewModel.describe(new ReceptionSummary(UUID.randomUUID(), "x", "DRAFT",
                Instant.parse("2026-07-01T10:00:00Z"), 1, 1))).isEqualTo("Ouvert le 01/07 à 11:00 · 1 ligne · 1 pièce");
        assertThat(ReceptionsViewModel.describe(new ReceptionSummary(UUID.randomUUID(), "x", "DRAFT",
                Instant.parse("2026-07-01T10:00:00Z"), 0, 0))).isEqualTo("Ouvert le 01/07 à 11:00 · vide");
    }
}
