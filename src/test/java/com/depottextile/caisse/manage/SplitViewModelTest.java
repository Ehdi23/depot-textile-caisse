package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.SplitPart;
import com.depottextile.caisse.api.StockSplit;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.Variant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SplitViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID STORE = UUID.randomUUID();
    private static final VariantRow LOT = new VariantRow(new Variant(UUID.randomUUID(), "RB", null, null, null, true),
            36);
    private static final VariantRow M_ROUGE = new VariantRow(
            new Variant(UUID.randomUUID(), "RB-M", "M", "Rouge", null, true), 5);

    private final List<StockSplit> sent = new ArrayList<>();
    private final List<UUID> attempted = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<String> done = new ArrayList<>();
    private String refusal;
    private final UnusedCatalogApi catalog = new UnusedCatalogApi() {
        @Override
        public void splitStock(Session session, StockSplit split) {
            attempted.add(split.requestId());
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            sent.add(split);
        }
    };
    private final SplitViewModel model = new SplitViewModel(catalog, SESSION, STORE, Runnable::run, Runnable::run);

    @Test
    void startingOffersTwoEmptyLinesAndSaysNothingIsSplitYet() {
        model.start(LOT);

        assertThat(model.getRows()).hasSize(2);
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 0 / 36 — 36 restent sur le lot");
        assertThat(model.tooManyProperty().get()).isFalse();
    }

    @Test
    void theCountFollowsWhatIsTypedAndWarnsWhenItGoesOverTheStock() {
        model.start(LOT);
        model.getRows().get(0).quantityProperty().set("12");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 12 / 36 — 24 restent sur le lot");

        model.getRows().get(1).quantityProperty().set(" 24 ");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 36 / 36 — complet");
        assertThat(model.tooManyProperty().get()).isFalse();

        model.getRows().get(1).quantityProperty().set("25");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 37 / 36 — trop");
        assertThat(model.tooManyProperty().get()).isTrue();

        model.getRows().get(1).quantityProperty().set("beaucoup");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 12 / 36 — 24 restent sur le lot");
        assertThat(model.tooManyProperty().get()).isFalse();
    }

    @Test
    void aLineAddedIsCountedAndALineRemovedIsNot() {
        model.start(LOT);
        model.addRow();
        model.getRows().get(2).quantityProperty().set("6");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 6 / 36 — 30 restent sur le lot");

        model.remove(model.getRows().get(2));

        assertThat(model.getRows()).hasSize(2);
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 0 / 36 — 36 restent sur le lot");
    }

    @Test
    void theLastLineCannotBeRemovedItIsEmptiedInstead() {
        model.start(LOT);
        model.remove(model.getRows().get(0));
        fill(0, "M", "Rouge", "12");

        model.remove(model.getRows().get(0));

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.getRows().get(0).sizeProperty().get()).isEmpty();
        assertThat(model.getRows().get(0).colourProperty().get()).isEmpty();
        assertThat(model.getRows().get(0).quantityProperty().get()).isEmpty();
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 0 / 36 — 36 restent sur le lot");
    }

    @Test
    void theLotIsSplitIntoTheLinesFilledTrimmedAndTheEmptyOnesAreLeftOut() {
        model.whenDone(() -> done.add("done"));
        model.start(LOT);
        fill(0, " M ", " Rouge ", " 12 ");
        model.addRow();
        fill(2, "", "Bleu", "10");

        model.split();

        assertThat(sent).hasSize(1);
        StockSplit split = sent.get(0);
        assertThat(split.requestId()).isNotNull();
        assertThat(split.storeId()).isEqualTo(STORE);
        assertThat(split.variantId()).isEqualTo(LOT.variant().id());
        assertThat(split.parts()).containsExactly(new SplitPart("M", "Rouge", 12), new SplitPart(null, "Bleu", 10));
        assertThat(model.noticeProperty().get()).isEqualTo("22 pièces réparties.");
        assertThat(done).containsExactly("done");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void theSameRequestIsSentAgainAfterAFailureSoThatItCannotCountTwice() {
        model.start(LOT);
        fill(0, "M", "", "12");
        refusal = "Le serveur de la boutique ne répond pas.";
        model.split();
        refusal = null;

        model.split();

        assertThat(sent).hasSize(1);
        assertThat(attempted).hasSize(2);
        assertThat(attempted.get(0)).isEqualTo(attempted.get(1));
    }

    @Test
    void anotherLotOrTheSameLotOpenedAgainIsAnotherRequest() {
        model.start(LOT);
        fill(0, "M", "", "12");
        model.split();
        model.addRow();
        model.start(LOT);
        assertThat(model.getRows()).hasSize(2);
        fill(0, "M", "", "12");

        model.split();

        assertThat(sent.get(0).requestId()).isNotEqualTo(sent.get(1).requestId());
    }

    @Test
    void eachMistakeIsRefusedWithoutAskingTheServer() {
        model.start(LOT);
        assertThat(refusalOf()).isEqualTo("Indiquez au moins une taille ou une couleur.");

        fill(0, "", "", "12");
        assertThat(refusalOf()).isEqualTo("Indiquez une taille ou une couleur pour chaque ligne.");

        fill(0, "M", "", "");
        assertThat(refusalOf()).isEqualTo("Indiquez le nombre de pièces de « M ».");
        fill(0, "M", "", "0");
        assertThat(refusalOf()).isEqualTo("Indiquez le nombre de pièces de « M ».");

        fill(0, "M", "", "12");
        fill(1, " m ", "", "3");
        assertThat(refusalOf()).isEqualTo("« m » est saisi deux fois.");

        fill(1, "L", "", "25");
        assertThat(refusalOf()).isEqualTo("Vous répartissez 37 pièces pour 36 en stock.");

        assertThat(sent).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void theLotCannotBeSplitIntoItselfWhateverTheCase() {
        model.start(M_ROUGE);
        fill(0, " m ", "ROUGE", "2");
        assertThat(refusalOf()).isEqualTo("« m · ROUGE » est la variante de départ : ses pièces y restent déjà.");

        model.start(LOT);
        fill(0, "M", "", "2");
        model.split();

        assertThat(sent).hasSize(1);
    }

    @Test
    void aSinglePieceCanBeMovedAndTheSameNoticeIsSaidAgain() {
        List<String> said = new ArrayList<>();
        model.noticeProperty().addListener((property, before, now) -> said.add(now));
        model.start(LOT);
        fill(0, "M", "", "1");

        model.split();
        model.split();

        assertThat(sent).hasSize(2);
        assertThat(said).containsExactly("1 pièce répartie.", "", "1 pièce répartie.");
    }

    @Test
    void theWholeLotCanBeSplit() {
        model.start(LOT);
        fill(0, "M", "", "36");

        model.split();

        assertThat(sent).hasSize(1);
    }

    @Test
    void theSameRefusalIsSaidAgainWhenTheSameMistakeIsMadeAgain() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        model.start(LOT);

        model.split();
        model.split();

        assertThat(said).containsExactly("Indiquez au moins une taille ou une couleur.", "",
                "Indiquez au moins une taille ou une couleur.");
    }

    @Test
    void aRefusalOfTheServerIsSaidThenForgottenAtTheNextSuccess() {
        model.whenDone(() -> done.add("done"));
        model.start(LOT);
        fill(0, "M", "", "12");
        refusal = "Stock insuffisant : 3 disponible(s) dans cette boutique.";

        model.split();

        assertThat(model.messageProperty().get())
                .isEqualTo("Stock insuffisant : 3 disponible(s) dans cette boutique.");
        assertThat(done).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.noticeProperty().get()).isEmpty();

        refusal = null;
        model.split();

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aSecondClickWhileTheServerWorksSplitsNothingMore() {
        SplitViewModel slow = new SplitViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);
        slow.start(LOT);
        slow.getRows().get(0).sizeProperty().set("M");
        slow.getRows().get(0).quantityProperty().set("12");

        slow.split();
        slow.split();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(sent).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsReportedBeforeTheScreenThreadTakesIt() {
        SplitViewModel offScreen = new SplitViewModel(catalog, SESSION, STORE, Runnable::run, waiting::add);
        offScreen.whenDone(() -> done.add("done"));
        offScreen.start(LOT);
        offScreen.getRows().get(0).sizeProperty().set("M");
        offScreen.getRows().get(0).quantityProperty().set("12");

        offScreen.split();

        assertThat(done).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(done).containsExactly("done");
    }

    private void fill(int row, String size, String colour, String quantity) {
        model.getRows().get(row).sizeProperty().set(size);
        model.getRows().get(row).colourProperty().set(colour);
        model.getRows().get(row).quantityProperty().set(quantity);
    }

    private String refusalOf() {
        model.split();
        return model.messageProperty().get();
    }
}
