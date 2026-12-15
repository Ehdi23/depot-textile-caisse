package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.NewProduct;
import com.depottextile.caisse.api.NewVariant;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.StockCorrection;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.Variant;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class NewArticleViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID STORE = UUID.randomUUID();
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");
    private static final Named ATLAS = new Named(UUID.randomUUID(), "Atlas");

    private final FakeCatalog catalog = new FakeCatalog();
    private final List<Runnable> waiting = new ArrayList<>();
    private final List<UUID> opened = new ArrayList<>();
    private final NewArticleViewModel model = new NewArticleViewModel(catalog, SESSION, STORE, Runnable::run,
            Runnable::run);

    @Test
    void loadingOffersTheCategoriesAndTheBrandsAfterTheChoiceOfNone() {
        model.load();

        assertThat(model.getCategories()).containsExactly(NewArticleViewModel.NONE, HAUTS);
        assertThat(model.getBrands()).containsExactly(NewArticleViewModel.NONE, ATLAS);
        assertThat(model.categoryProperty().get()).isEqualTo(NewArticleViewModel.NONE);
        assertThat(model.brandProperty().get()).isEqualTo(NewArticleViewModel.NONE);
        assertThat(model.alertThresholdProperty().get()).isEqualTo("3");
        assertThat(model.form().nameProperty()).isSameAs(model.nameProperty());
    }

    @Test
    void aLoadThatFailsSaysWhy() {
        catalog.refusal = "Le serveur de la boutique ne répond pas.";

        model.load();

        assertThat(model.messageProperty().get()).isEqualTo("Le serveur de la boutique ne répond pas.");
    }

    @Test
    void theArticleIsCreatedWithWhatWasTypedAndItsSheetIsOpened() {
        model.whenCreated(opened::add);
        fill();
        model.referenceProperty().set(" CH-001 ");
        model.descriptionProperty().set(" Coton ");
        model.categoryProperty().set(HAUTS);
        model.brandProperty().set(ATLAS);
        model.alertThresholdProperty().set("5");
        model.drafts().addSize("M");
        model.drafts().addSize("L");
        model.drafts().getRows().get(1).barcodeProperty().set(" 6130000009028 ");

        model.create();

        assertThat(catalog.created).containsExactly(new NewProduct(catalog.created.get(0).requestId(), "CH-001",
                "Chemise", "Coton", HAUTS.id(),
                ATLAS.id(), new BigDecimal("1000"), new BigDecimal("2500.50"), 5,
                List.of(new NewVariant("M", null, null), new NewVariant("L", null, "6130000009028"))));
        assertThat(catalog.corrections).isEmpty();
        assertThat(opened).containsExactly(catalog.made.id());
        assertThat(model.noticeProperty().get()).isEqualTo("Article « Chemise » créé.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void whatIsLeftEmptyIsSentAsNothing() {
        fill();

        model.create();

        NewProduct sent = catalog.created.get(0);
        assertThat(sent.reference()).isNull();
        assertThat(sent.description()).isNull();
        assertThat(sent.categoryId()).isNull();
        assertThat(sent.brandId()).isNull();
        assertThat(sent.alertThreshold()).isEqualTo(3);
        assertThat(sent.variants()).containsExactly(new NewVariant(null, null, null));
    }

    @Test
    void theStartingStockOfEachVariantIsRecordedInTheStoreOfTheRegister() {
        fill();
        model.drafts().addSize("M");
        model.drafts().addSize("L");
        model.drafts().addColour("Bleu");
        model.drafts().getRows().get(0).stockProperty().set(" 12 ");
        model.drafts().getRows().get(1).stockProperty().set("0");

        model.create();

        UUID mBleu = catalog.made.variants().get(0).id();
        assertThat(catalog.corrections).containsExactly(new StockCorrection(mBleu, STORE, 12, "Stock de départ"));
    }

    @Test
    void twoVariantsThatDifferOnlyByWhichOfSizeOrColourIsSetKeepTheirOwnStock() {
        fill();
        catalog.answerVariants = List.of(new Variant(UUID.randomUUID(), null, "Noir", null, null, true),
                new Variant(UUID.randomUUID(), null, null, "Noir", null, true));
        model.drafts().addColour("Noir");
        model.drafts().getRows().get(0).stockProperty().set("4");

        model.create();

        assertThat(catalog.corrections).extracting(StockCorrection::variantId)
                .containsExactly(catalog.answerVariants.get(1).id());
    }

    @Test
    void aStockThatCannotBeRecordedIsSaidButTheArticleCreatedIsStillOpened() {
        model.whenCreated(opened::add);
        fill();
        model.drafts().getRows().get(0).stockProperty().set("3");
        catalog.stockRefusal = "Accès refusé.";

        model.create();

        assertThat(opened).hasSize(1);
        assertThat(model.messageProperty().get())
                .isEqualTo("Article « Chemise » créé, mais son stock de départ n'a pas été enregistré : Accès refusé.");
        assertThat(model.noticeProperty().get()).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void eachThingMissingIsRefusedInTurnWithoutAskingTheServer() {
        assertThat(refusalAfter(() -> { })).isEqualTo("Le nom est obligatoire.");
        assertThat(refusalAfter(() -> model.nameProperty().set("Chemise"))).isEqualTo("Indiquez le prix d'achat.");
        assertThat(refusalAfter(() -> model.purchasePriceProperty().set("1 000")))
                .isEqualTo("Indiquez le prix de vente.");
        model.salePriceProperty().set("2500");
        assertThat(refusalAfter(() -> model.alertThresholdProperty().set("")))
                .isEqualTo("Le seuil d'alerte est un nombre entier, zéro ou plus.");
        model.alertThresholdProperty().set("0");
        assertThat(refusalAfter(() -> model.drafts().getRows().get(0).stockProperty().set("beaucoup")))
                .isEqualTo("Le stock de départ de « Modèle unique » est un nombre entier, zéro ou plus.");
        model.drafts().getRows().get(0).stockProperty().set("");
        model.drafts().addSize("M");
        model.drafts().addSize("L");
        model.drafts().getRows().get(0).barcodeProperty().set("613");
        assertThat(refusalAfter(() -> model.drafts().getRows().get(1).barcodeProperty().set("613")))
                .isEqualTo("Le code-barres « 613 » est saisi deux fois.");

        assertThat(catalog.created).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void theSameRefusalIsSaidAgainWhenTheSameMistakeIsMadeAgain() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));

        model.create();
        model.create();

        assertThat(said).containsExactly("Le nom est obligatoire.", "", "Le nom est obligatoire.");
    }

    @Test
    void aRefusalOfTheServerIsSaidAndTheFormStaysToBeCorrected() {
        model.whenCreated(opened::add);
        fill();
        catalog.refusal = "Un produit porte déjà la référence « CH-001 ».";

        model.create();

        assertThat(model.messageProperty().get()).isEqualTo("Un produit porte déjà la référence « CH-001 ».");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(opened).isEmpty();
        assertThat(model.nameProperty().get()).isEqualTo("  Chemise ");

        catalog.refusal = null;
        model.create();

        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(opened).hasSize(1);
    }

    @Test
    void aFormKeepsOneRequestIdentifierSoThatARetryCannotCreateTheArticleTwice() {
        fill();
        catalog.refusal = "Le serveur de la boutique ne répond pas.";
        model.create();
        catalog.refusal = null;
        model.create();
        NewArticleViewModel other = new NewArticleViewModel(catalog, SESSION, STORE, Runnable::run, Runnable::run);
        other.nameProperty().set("Robe");
        other.purchasePriceProperty().set("1");
        other.salePriceProperty().set("2");
        other.create();

        assertThat(catalog.attempted).hasSize(3);
        assertThat(catalog.attempted.get(0)).isNotNull().isEqualTo(catalog.attempted.get(1));
        assertThat(catalog.attempted.get(2)).isNotEqualTo(catalog.attempted.get(0));
    }

    @Test
    void aSecondClickWhileTheServerWorksCreatesNothingMore() {
        NewArticleViewModel slow = new NewArticleViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);
        slow.nameProperty().set("Chemise");
        slow.purchasePriceProperty().set("1000");
        slow.salePriceProperty().set("2500");

        slow.create();
        slow.create();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(catalog.created).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsReportedBeforeTheScreenThreadTakesIt() {
        NewArticleViewModel offScreen = new NewArticleViewModel(catalog, SESSION, STORE, Runnable::run,
                waiting::add);
        offScreen.whenCreated(opened::add);
        offScreen.nameProperty().set("Chemise");
        offScreen.purchasePriceProperty().set("1000");
        offScreen.salePriceProperty().set("2500");

        offScreen.create();

        assertThat(opened).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(opened).hasSize(1);
    }

    @Test
    void theMarginFollowsThePricesTypedAndWarnsOfALoss() {
        assertThat(model.marginProperty().get()).isEqualTo("—");
        assertThat(model.lossProperty().get()).isFalse();

        model.purchasePriceProperty().set("800");
        assertThat(model.marginProperty().get()).isEqualTo("—");

        model.salePriceProperty().set("1 500");
        assertThat(model.marginProperty().get()).isEqualTo("700,00 DA · 47 %");
        assertThat(model.lossProperty().get()).isFalse();

        model.purchasePriceProperty().set("2000");
        assertThat(model.marginProperty().get()).isEqualTo("-500,00 DA · -33 %");
        assertThat(model.lossProperty().get()).isTrue();

        model.salePriceProperty().set("cher");
        assertThat(model.marginProperty().get()).isEqualTo("—");
        assertThat(model.lossProperty().get()).isFalse();
    }

    @Test
    void theMissingCodesAreFilledWithHouseCodes() {
        model.drafts().addSize("M");
        model.drafts().addSize("L");
        model.drafts().getRows().get(0).barcodeProperty().set("613");

        model.fillMissingCodes();

        String made = model.drafts().getRows().get(1).barcodeProperty().get();
        assertThat(made).hasSize(13).startsWith("2").containsOnlyDigits();
        assertThat(made).isNotEqualTo("2000000000008");
        assertThat(model.drafts().getRows().get(0).barcodeProperty().get()).isEqualTo("613");
    }

    private void fill() {
        model.nameProperty().set("  Chemise ");
        model.purchasePriceProperty().set("1000");
        model.salePriceProperty().set("2 500,50");
    }

    private String refusalAfter(Runnable change) {
        change.run();
        model.create();
        return model.messageProperty().get();
    }

    private static final class FakeCatalog extends UnusedCatalogApi {

        private final List<NewProduct> created = new ArrayList<>();
        private final List<StockCorrection> corrections = new ArrayList<>();
        private final List<UUID> attempted = new ArrayList<>();
        private List<Variant> answerVariants;
        private Product made;
        private String refusal;
        private String stockRefusal;

        @Override
        public List<Named> names(Session session, NameKind kind) {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            return kind == NameKind.CATEGORY ? List.of(HAUTS) : List.of(ATLAS);
        }

        @Override
        public Product createProduct(Session session, NewProduct product) {
            attempted.add(product.requestId());
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            created.add(product);
            List<Variant> variants = answerVariants != null ? answerVariants : product.variants().stream()
                    .map(asked -> new Variant(UUID.randomUUID(), null, asked.size(), asked.colour(),
                            asked.barcode(), true))
                    .collect(Collectors.toList());
            made = new Product(UUID.randomUUID(), "ART-001", product.name(), null, null, null,
                    product.purchasePrice(), product.salePrice(), product.alertThreshold(), true, variants);
            return made;
        }

        @Override
        public void correctStock(Session session, StockCorrection correction) {
            if (stockRefusal != null) {
                throw new ApiException(stockRefusal);
            }
            corrections.add(correction);
        }
    }
}
