package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.NewVariant;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.ProductEdit;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.StockCorrection;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.Variant;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArticleEditViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID STORE = UUID.randomUUID();
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");
    private static final Named ROBES = new Named(UUID.randomUUID(), "Robes");
    private static final Named ATLAS = new Named(UUID.randomUUID(), "Atlas");
    private static final Variant M = new Variant(UUID.randomUUID(), "TS-M", "M", null, "613", true);
    private static final Product SHIRT = new Product(UUID.randomUUID(), "TS-001", "T-shirt", "Coton", HAUTS, null,
            new BigDecimal("800.00"), new BigDecimal("1500.00"), 3, true, List.of(M));

    private final FakeCatalog catalog = new FakeCatalog();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<String> done = new ArrayList<>();
    private final ArticleEditViewModel model = new ArticleEditViewModel(catalog, SESSION, STORE, Runnable::run,
            Runnable::run);

    @Test
    void editingFillsTheFormWithTheArticleAndOffersTheNames() {
        model.edit(SHIRT);

        assertThat(model.form().nameProperty().get()).isEqualTo("T-shirt");
        assertThat(model.form().descriptionProperty().get()).isEqualTo("Coton");
        assertThat(model.form().purchasePriceProperty().get()).isEqualTo("800,00");
        assertThat(model.form().salePriceProperty().get()).isEqualTo("1 500,00");
        assertThat(model.form().alertThresholdProperty().get()).isEqualTo("3");
        assertThat(model.form().categoryProperty().get()).isEqualTo(HAUTS);
        assertThat(model.form().brandProperty().get()).isEqualTo(ArticleForm.NONE);
        assertThat(model.activeProperty().get()).isTrue();
        assertThat(model.form().getCategories()).containsExactly(ArticleForm.NONE, HAUTS, ROBES);
        assertThat(model.form().getBrands()).containsExactly(ArticleForm.NONE, ATLAS);
    }

    @Test
    void anArticleWithoutDescriptionAndInactiveIsShownSo() {
        model.edit(SHIRT);
        model.edit(new Product(SHIRT.id(), "TS-001", "T-shirt", null, null, ATLAS, BigDecimal.ONE, BigDecimal.TEN,
                0, false, List.of()));

        assertThat(model.form().descriptionProperty().get()).isEmpty();
        assertThat(model.form().purchasePriceProperty().get()).isEqualTo("1,00");
        assertThat(model.form().salePriceProperty().get()).isEqualTo("10,00");
        assertThat(model.form().alertThresholdProperty().get()).isEqualTo("0");
        assertThat(model.form().categoryProperty().get()).isEqualTo(ArticleForm.NONE);
        assertThat(model.form().brandProperty().get()).isEqualTo(ATLAS);
        assertThat(model.activeProperty().get()).isFalse();
    }

    @Test
    void openingTheFormTwiceOffersEachNameOnce() {
        model.edit(SHIRT);
        model.edit(SHIRT);

        assertThat(model.form().getCategories()).containsExactly(ArticleForm.NONE, HAUTS, ROBES);
    }

    @Test
    void savingSendsTheWholeSheetAndReportsIt() {
        model.whenDone(() -> done.add("done"));
        model.edit(SHIRT);
        model.form().nameProperty().set(" T-shirt col V ");
        model.form().descriptionProperty().set("  ");
        model.form().categoryProperty().set(ROBES);
        model.form().brandProperty().set(ATLAS);
        model.form().alertThresholdProperty().set("5");
        model.activeProperty().set(false);

        model.save(SHIRT);

        assertThat(catalog.edits).containsExactly(new ProductEdit("T-shirt col V", null, ROBES.id(), ATLAS.id(),
                new BigDecimal("800.00"), new BigDecimal("1500.00"), 5, false));
        assertThat(catalog.edited).containsExactly(SHIRT.id());
        assertThat(model.noticeProperty().get()).isEqualTo("Article enregistré.");
        assertThat(done).containsExactly("done");
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aNewSalePriceIsSaidToBeWrittenInTheJournal() {
        model.edit(SHIRT);
        model.form().salePriceProperty().set("1 600");

        model.save(SHIRT);

        assertThat(model.noticeProperty().get())
                .isEqualTo("Article enregistré. Le changement de prix est inscrit au journal.");
    }

    @Test
    void theSamePriceTypedAnotherWayIsNotAChangeOfPrice() {
        model.edit(SHIRT);
        model.form().salePriceProperty().set("1 500");

        model.save(SHIRT);

        assertThat(model.noticeProperty().get()).isEqualTo("Article enregistré.");
    }

    @Test
    void aSheetWithAFlawIsRefusedWithoutAskingTheServer() {
        model.whenDone(() -> done.add("done"));
        model.edit(SHIRT);
        model.form().nameProperty().set(" ");

        model.save(SHIRT);

        assertThat(model.messageProperty().get()).isEqualTo("Le nom est obligatoire.");
        assertThat(catalog.edits).isEmpty();
        assertThat(done).isEmpty();
    }

    @Test
    void aVariantIsAddedWithWhatWasTypedTrimmedOrNothing() {
        model.whenDone(() -> done.add("done"));

        model.addVariant(SHIRT, new NewVariant(" L ", "  ", " 614 "));
        model.addVariant(SHIRT, new NewVariant(null, "Noir", null));

        assertThat(catalog.added).containsExactly(new NewVariant("L", null, "614"), new NewVariant(null, "Noir", null));
        assertThat(catalog.edited).containsExactly(SHIRT.id(), SHIRT.id());
        assertThat(model.noticeProperty().get()).isEqualTo("Variante ajoutée, stock à zéro.");
        assertThat(done).hasSize(2);
    }

    @Test
    void aVariantIsRelabelledWithWhatWasTypedTrimmedOrNothing() {
        model.whenDone(() -> done.add("done"));

        model.changeVariant(SHIRT, new Variant(M.id(), "ignored", " L ", " Rouge ", "  ", true));

        assertThat(catalog.changed).containsExactly(new Variant(M.id(), "ignored", "L", "Rouge", null, true));
        assertThat(catalog.edited).containsExactly(SHIRT.id());
        assertThat(model.noticeProperty().get()).isEqualTo("Variante enregistrée.");
        assertThat(done).containsExactly("done");
    }

    @Test
    void theLastVariantOnSaleOfAnArticleOnSaleCannotBeStoppedAlone() {
        model.changeVariant(SHIRT, new Variant(M.id(), null, "M", null, "613", false));

        assertThat(catalog.changed).isEmpty();
        assertThat(model.messageProperty().get())
                .isEqualTo("C'est la dernière variante en vente : rendez plutôt l'article inactif.");
    }

    @Test
    void aVariantIsStoppedWhenAnotherOneStaysOnSaleOrWhenTheArticleIsInactive() {
        Variant other = new Variant(UUID.randomUUID(), "TS-L", "L", null, null, true);
        Variant stopped = new Variant(UUID.randomUUID(), "TS-X", "XL", null, null, false);
        Product two = new Product(SHIRT.id(), "TS-001", "T-shirt", null, null, null, BigDecimal.ONE, BigDecimal.TEN,
                0, true, List.of(M, other, stopped));
        Product inactive = new Product(SHIRT.id(), "TS-001", "T-shirt", null, null, null, BigDecimal.ONE,
                BigDecimal.TEN, 0, false, List.of(M));
        Variant off = new Variant(M.id(), null, "M", null, "613", false);

        model.changeVariant(two, off);
        model.changeVariant(inactive, off);

        assertThat(catalog.changed).containsExactly(off, off);
    }

    @Test
    void aVariantAlreadyStoppedCanBeRelabelledEvenWhenItIsTheOnlyOne() {
        Variant stopped = new Variant(M.id(), null, "M", null, null, false);
        Product one = new Product(SHIRT.id(), "TS-001", "T-shirt", null, null, null, BigDecimal.ONE, BigDecimal.TEN,
                0, true, List.of(stopped));

        model.changeVariant(one, new Variant(M.id(), null, "L", null, null, false));

        assertThat(catalog.changed).hasSize(1);
    }

    @Test
    void aStockIsSetToWhatWasCountedWithItsReason() {
        model.whenDone(() -> done.add("done"));

        model.correct(new VariantRow(M, 12), " 9 ", " Inventaire ");

        assertThat(catalog.corrections).containsExactly(new StockCorrection(M.id(), STORE, 9, "Inventaire"));
        assertThat(model.noticeProperty().get()).isEqualTo("Stock corrigé et inscrit au journal.");
        assertThat(done).containsExactly("done");
    }

    @Test
    void aCountEqualToTheStockKnownChangesNothingAndSaysSo() {
        model.whenDone(() -> done.add("done"));

        model.correct(new VariantRow(M, 12), "12", "Inventaire");

        assertThat(catalog.corrections).isEmpty();
        assertThat(model.noticeProperty().get()).isEqualTo("Le stock était déjà à ce niveau : rien à corriger.");
        assertThat(done).containsExactly("done");
    }

    @Test
    void aCountThatIsNotAQuantityOrAMissingReasonIsRefused() {
        model.whenDone(() -> done.add("done"));

        model.correct(new VariantRow(M, 12), "-3", "Inventaire");
        assertThat(model.messageProperty().get()).isEqualTo("Indiquez la quantité comptée, zéro ou plus.");

        model.correct(new VariantRow(M, 12), "", "Inventaire");
        assertThat(model.messageProperty().get()).isEqualTo("Indiquez la quantité comptée, zéro ou plus.");

        model.correct(new VariantRow(M, 12), "3", "  ");
        assertThat(model.messageProperty().get()).isEqualTo("Le motif est obligatoire.");

        model.correct(new VariantRow(M, 12), "3", null);
        assertThat(model.messageProperty().get()).isEqualTo("Le motif est obligatoire.");

        assertThat(catalog.corrections).isEmpty();
        assertThat(done).isEmpty();
    }

    @Test
    void aStockCanBeCorrectedDownToZero() {
        model.correct(new VariantRow(M, 12), "0", "Vol");

        assertThat(catalog.corrections).containsExactly(new StockCorrection(M.id(), STORE, 0, "Vol"));
    }

    @Test
    void aRefusalOfTheServerIsSaidEvenTwiceAndNothingIsReportedDone() {
        model.whenDone(() -> done.add("done"));
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        catalog.refusal = "Le code-barres « 614 » est déjà utilisé.";

        model.addVariant(SHIRT, new NewVariant("L", null, "614"));
        model.addVariant(SHIRT, new NewVariant("L", null, "614"));

        assertThat(said).containsExactly("Le code-barres « 614 » est déjà utilisé.", "",
                "Le code-barres « 614 » est déjà utilisé.");
        assertThat(done).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.noticeProperty().get()).isEmpty();

        catalog.refusal = null;
        model.addVariant(SHIRT, new NewVariant("L", null, "614"));

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void theSameNoticeIsSaidAgainWhenTheSameThingIsDoneAgain() {
        List<String> said = new ArrayList<>();
        model.noticeProperty().addListener((property, before, now) -> said.add(now));

        model.correct(new VariantRow(M, 12), "9", "Casse");
        model.correct(new VariantRow(M, 9), "8", "Casse");

        assertThat(said).containsExactly("Stock corrigé et inscrit au journal.", "",
                "Stock corrigé et inscrit au journal.");
    }

    @Test
    void aSecondClickWhileTheServerWorksDoesNothingMore() {
        ArticleEditViewModel slow = new ArticleEditViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);

        slow.correct(new VariantRow(M, 12), "9", "Casse");
        slow.correct(new VariantRow(M, 12), "9", "Casse");
        slow.addVariant(SHIRT, new NewVariant("L", null, null));

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(catalog.corrections).hasSize(1);
        assertThat(catalog.added).isEmpty();
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsReportedBeforeTheScreenThreadTakesIt() {
        ArticleEditViewModel offScreen = new ArticleEditViewModel(catalog, SESSION, STORE, Runnable::run,
                waiting::add);
        offScreen.whenDone(() -> done.add("done"));

        offScreen.correct(new VariantRow(M, 12), "9", "Casse");

        assertThat(done).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(done).containsExactly("done");
    }

    @Test
    void aLoadOfTheNamesThatFailsSaysWhy() {
        catalog.refusal = "Le serveur de la boutique ne répond pas.";

        model.edit(SHIRT);

        assertThat(model.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");
    }

    private static final class FakeCatalog extends UnusedCatalogApi {

        private final List<ProductEdit> edits = new ArrayList<>();
        private final List<UUID> edited = new ArrayList<>();
        private final List<NewVariant> added = new ArrayList<>();
        private final List<StockCorrection> corrections = new ArrayList<>();
        private final List<Variant> changed = new ArrayList<>();
        private String refusal;

        @Override
        public List<Named> names(Session session, NameKind kind) {
            refuseIfAsked();
            return kind == NameKind.CATEGORY ? List.of(HAUTS, ROBES) : List.of(ATLAS);
        }

        @Override
        public Product updateProduct(Session session, UUID id, ProductEdit edit) {
            refuseIfAsked();
            edited.add(id);
            edits.add(edit);
            return SHIRT;
        }

        @Override
        public Variant addVariant(Session session, UUID productId, NewVariant variant) {
            refuseIfAsked();
            edited.add(productId);
            added.add(variant);
            return M;
        }

        @Override
        public Variant updateVariant(Session session, UUID productId, Variant variant) {
            refuseIfAsked();
            edited.add(productId);
            changed.add(variant);
            return variant;
        }

        @Override
        public void correctStock(Session session, StockCorrection correction) {
            refuseIfAsked();
            corrections.add(correction);
        }

        private void refuseIfAsked() {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
        }
    }
}
