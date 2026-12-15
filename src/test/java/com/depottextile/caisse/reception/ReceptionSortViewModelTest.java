package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Cartons;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.ReceptionLine.Quantities;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedReceptionApi;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReceptionSortViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID RECEPTION = UUID.randomUUID();
    private static final Named ZARA = new Named(UUID.randomUUID(), "Zara");
    private static final Named ATLAS = new Named(UUID.randomUUID(), "Atlas");
    private static final ReceptionLine SORTED = line(ZARA, 48, new Cartons(4, 12), new Quantities(48, 48, 0, 48));
    private static final ReceptionLine SHORT = line(ZARA, 24, new Cartons(1, 12), new Quantities(24, 12, -12, 5));
    private static final ReceptionLine UNTOUCHED = line(ATLAS, null, new Cartons(3, 12), new Quantities(36, 36, 0, 0));

    private final List<ReceptionLine> lines = new ArrayList<>();
    private final List<UUID> asked = new ArrayList<>();
    private final List<UUID> validations = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<String> done = new ArrayList<>();
    private String refusal;
    private final UnusedReceptionApi api = new UnusedReceptionApi() {
        @Override
        public Reception reception(Session session, UUID id) {
            refuseIfAsked();
            asked.add(id);
            return now();
        }

        @Override
        public Reception validate(Session session, UUID receptionId) {
            refuseIfAsked();
            validations.add(receptionId);
            return now();
        }
    };
    private final ReceptionSortViewModel model = new ReceptionSortViewModel(api, SESSION, Runnable::run,
            Runnable::run);

    private void refuseIfAsked() {
        if (refusal != null) {
            throw new ApiException(refusal);
        }
    }

    private Reception now() {
        return new Reception(RECEPTION, UUID.randomUUID(), "Conteneur", "DRAFT", true, null, List.copyOf(lines));
    }

    @Test
    void openingShowsEveryLineTheTotalsAndTheBrandsToFilterBy() {
        lines.addAll(List.of(SORTED, SHORT, UNTOUCHED));

        model.open(RECEPTION);

        assertThat(asked).containsExactly(RECEPTION);
        assertThat(model.receptionId()).isEqualTo(RECEPTION);
        assertThat(model.titleProperty().get()).isEqualTo("Conteneur");
        assertThat(model.getShown()).containsExactly(SORTED, SHORT, UNTOUCHED);
        assertThat(model.getFilters()).containsExactly(ReceptionSortViewModel.EVERYTHING,
                ReceptionSortViewModel.TO_SORT, ReceptionSortViewModel.GAPS, ZARA, ATLAS);
        assertThat(model.announcedProperty().get()).isEqualTo("108");
        assertThat(model.countedProperty().get()).isEqualTo("96");
        assertThat(model.gapProperty().get()).isEqualTo("-12");
        assertThat(model.leftProperty().get()).isEqualTo("43");
    }

    @Test
    void theFiltersKeepTheLinesToSortTheGapsOrOneBrand() {
        lines.addAll(List.of(SORTED, SHORT, UNTOUCHED));
        model.open(RECEPTION);

        model.filterProperty().set(ReceptionSortViewModel.TO_SORT);
        assertThat(model.getShown()).containsExactly(SHORT, UNTOUCHED);

        model.filterProperty().set(ReceptionSortViewModel.GAPS);
        assertThat(model.getShown()).containsExactly(SHORT);

        model.filterProperty().set(ZARA);
        assertThat(model.getShown()).containsExactly(SORTED, SHORT);

        model.filterProperty().set(ReceptionSortViewModel.EVERYTHING);
        assertThat(model.getShown()).hasSize(3);
    }

    @Test
    void openingAnotherReceptionComesBackToEveryLine() {
        lines.add(SORTED);
        model.open(RECEPTION);
        model.filterProperty().set(ReceptionSortViewModel.GAPS);

        model.open(RECEPTION);

        assertThat(model.filterProperty().get()).isEqualTo(ReceptionSortViewModel.EVERYTHING);
        assertThat(model.getShown()).containsExactly(SORTED);
    }

    @Test
    void aSortingSavedElsewhereIsShownWithTheFilterInPlace() {
        lines.addAll(List.of(SORTED, UNTOUCHED));
        model.open(RECEPTION);
        model.filterProperty().set(ReceptionSortViewModel.TO_SORT);
        lines.set(1, SORTED);

        model.show(now());

        assertThat(model.getShown()).isEmpty();
        assertThat(model.leftProperty().get()).isEqualTo("0");
        assertThat(model.filterProperty().get()).isEqualTo(ReceptionSortViewModel.TO_SORT);
        assertThat(model.getFilters()).hasSize(4);
    }

    @Test
    void aReceptionWithMoreThanAnnouncedShowsAPositiveGap() {
        lines.add(line(ZARA, 24, new Cartons(3, 12), new Quantities(24, 36, 12, 0)));

        model.open(RECEPTION);

        assertThat(model.gapProperty().get()).isEqualTo("+12");
    }

    @Test
    void validatingIsRefusedWhileLinesAreNotSortedAndShowsThem() {
        lines.addAll(List.of(SORTED, SHORT, UNTOUCHED));
        model.open(RECEPTION);

        model.validate();

        assertThat(validations).isEmpty();
        assertThat(model.messageProperty().get()).isEqualTo("2 lignes restent à trier avant de valider.");
        assertThat(model.filterProperty().get()).isEqualTo(ReceptionSortViewModel.TO_SORT);
        assertThat(model.getShown()).containsExactly(SHORT, UNTOUCHED);

        lines.remove(UNTOUCHED);
        model.show(now());
        model.validate();

        assertThat(model.messageProperty().get()).isEqualTo("1 ligne reste à trier avant de valider.");
    }

    @Test
    void anEmptyReceptionCannotBeValidatedEvenTwiceInARow() {
        List<String> said = new ArrayList<>();
        model.open(RECEPTION);
        model.messageProperty().addListener((property, before, now) -> said.add(now));

        model.validate();
        model.validate();

        assertThat(validations).isEmpty();
        assertThat(said).containsExactly("Rien à valider : cet arrivage est vide.", "",
                "Rien à valider : cet arrivage est vide.");
    }

    @Test
    void aReceptionFullySortedIsValidatedAndSaysHowManyPiecesEnteredTheStock() {
        model.whenValidated(() -> done.add("done"));
        lines.add(SORTED);
        model.open(RECEPTION);

        model.validate();

        assertThat(validations).containsExactly(RECEPTION);
        assertThat(model.noticeProperty().get()).isEqualTo("Réception validée : 48 pièces entrées en stock.");
        assertThat(done).containsExactly("done");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aValidationRefusedByTheServerIsSaidAndForgottenAtTheNextSuccess() {
        model.whenValidated(() -> done.add("done"));
        lines.add(SORTED);
        model.open(RECEPTION);
        refusal = "Cette réception est déjà validée.";

        model.validate();

        assertThat(model.messageProperty().get()).isEqualTo("Cette réception est déjà validée.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(done).isEmpty();
        assertThat(model.noticeProperty().get()).isEmpty();

        refusal = null;
        model.validate();

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void theSameNoticeIsSaidAgainForAnotherReceptionOfTheSameSize() {
        List<String> said = new ArrayList<>();
        model.noticeProperty().addListener((property, before, now) -> said.add(now));
        lines.add(SORTED);
        model.open(RECEPTION);

        model.validate();
        model.validate();

        assertThat(said).containsExactly("Réception validée : 48 pièces entrées en stock.", "",
                "Réception validée : 48 pièces entrées en stock.");
    }

    @Test
    void aSecondClickWhileTheServerWorksValidatesNothingMore() {
        ReceptionSortViewModel slow = new ReceptionSortViewModel(api, SESSION, waiting::add, Runnable::run);
        lines.add(SORTED);
        slow.open(RECEPTION);
        waiting.remove(0).run();

        slow.validate();
        slow.validate();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(validations).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void aLoadThatFailsSaysWhy() {
        refusal = "Réception introuvable.";

        model.open(RECEPTION);

        assertThat(model.messageProperty().get()).isEqualTo("Réception introuvable.");
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        ReceptionSortViewModel offScreen = new ReceptionSortViewModel(api, SESSION, Runnable::run, waiting::add);
        lines.add(SORTED);

        offScreen.open(RECEPTION);
        assertThat(offScreen.getShown()).isEmpty();
        waiting.remove(0).run();
        offScreen.validate();

        assertThat(offScreen.noticeProperty().get()).isEmpty();
        waiting.remove(0).run();
        assertThat(offScreen.noticeProperty().get()).isNotEmpty();
    }

    @Test
    void aLineSaysItsGapWhatIsSortedItsStateAndWhereItComesFrom() {
        assertThat(ReceptionLines.gapOf(SHORT)).isEqualTo("-12");
        assertThat(ReceptionLines.gapOf(SORTED)).isEqualTo("—");
        assertThat(ReceptionLines.signed(0)).isEqualTo("0");
        assertThat(ReceptionLines.signed(1)).isEqualTo("+1");
        assertThat(ReceptionLines.sortedOf(SHORT)).isEqualTo("5 / 12");
        assertThat(ReceptionLines.stateOf(SORTED)).isEqualTo("Trié");
        assertThat(ReceptionLines.stateOf(SHORT)).isEqualTo("En partie");
        assertThat(ReceptionLines.stateOf(UNTOUCHED)).isEqualTo("À trier");
        assertThat(ReceptionLines.sourceOf(SORTED)).isEqualTo("Facture · 4 cartons scannés");
        assertThat(ReceptionLines.sourceOf(SHORT)).isEqualTo("Facture · 1 carton scanné");
        assertThat(ReceptionLines.sourceOf(UNTOUCHED)).isEqualTo("3 cartons scannés");
        assertThat(ReceptionLines.sourceOf(line(ATLAS, 36, new Cartons(0, 12), new Quantities(36, 36, 0, 0))))
                .isEqualTo("Facture · non scanné");
    }

    private static ReceptionLine line(Named brand, Integer expected, Cartons cartons, Quantities quantities) {
        return new ReceptionLine(UUID.randomUUID(), brand, null, null, expected, null, cartons, List.of(), null,
                quantities, List.of());
    }
}
