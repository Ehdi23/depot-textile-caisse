package com.depottextile.caisse.reception;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Cartons;
import com.depottextile.caisse.api.LineRef;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ProductQuery;
import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.ReceptionLine.Quantities;
import com.depottextile.caisse.api.ReceptionPart;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.SortedPart;
import com.depottextile.caisse.api.Sorting;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.UnusedReceptionApi;
import com.depottextile.caisse.manage.ArticleForm;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LineSortViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final Named ZARA = new Named(UUID.randomUUID(), "Zara");
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");
    private static final ProductSummary SHIRT = new ProductSummary(UUID.randomUUID(), "TS-001", "T-shirt", "Hauts",
            "Atlas", new BigDecimal("1500.00"), true, 3, 3);
    private static final LineRef REF = new LineRef(UUID.randomUUID(), UUID.randomUUID());
    private static final ReceptionLine INVOICED = line(HAUTS, new BigDecimal("850.00"), new Cartons(2, 12),
            new Quantities(48, 24, -24, 0), List.of());
    private static final ReceptionLine PLAIN = line(null, null, new Cartons(2, 12), new Quantities(24, 24, 0, 0),
            List.of());

    private final List<Sorting> sent = new ArrayList<>();
    private final List<LineRef> where = new ArrayList<>();
    private final List<ProductQuery> queries = new ArrayList<>();
    private final List<Reception> saved = new ArrayList<>();
    private final List<Runnable> waiting = new ArrayList<>();
    private String refusal;
    private final UnusedReceptionApi api = new UnusedReceptionApi() {
        @Override
        public Reception sort(Session session, LineRef line, Sorting sorting) {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            where.add(line);
            sent.add(sorting);
            return new Reception(line.receptionId(), null, "Conteneur", "DRAFT", true, null, List.of());
        }
    };
    private final UnusedCatalogApi catalog = new UnusedCatalogApi() {
        @Override
        public List<ProductSummary> products(Session session, ProductQuery query) {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            queries.add(query);
            return List.of(SHIRT);
        }

        @Override
        public List<Named> names(Session session, NameKind kind) {
            return kind == NameKind.CATEGORY ? List.of(HAUTS) : List.of(ZARA);
        }
    };
    private final LineSortViewModel model = new LineSortViewModel(api, catalog, SESSION, Runnable::run,
            Runnable::run);

    @Test
    void startingOffersOneLineWithThePurchasePriceOfTheInvoiceAndTheChoices() {
        model.start(REF, INVOICED);

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.getRows().get(0).purchasePriceProperty().get()).isEqualTo("850,00");
        assertThat(model.getRows().get(0).isNew()).isTrue();
        assertThat(model.categoryProperty().get()).isEqualTo(HAUTS);
        assertThat(model.countedProperty().get()).isEqualTo("24");
        assertThat(model.getArticles()).containsExactly(SortRow.NEW_ARTICLE, SHIRT);
        assertThat(model.getCategories()).containsExactly(ArticleForm.NONE, HAUTS);
        assertThat(queries).containsExactly(new ProductQuery("", null, false));
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 0 / 24 — reste 24");
        assertThat(model.gapProperty().get()).isEqualTo("Écart -24 — il sera conservé");
        assertThat(model.offProperty().get()).isTrue();
    }

    @Test
    void aLineWithoutInvoiceStartsWithoutPriceCategoryOrGap() {
        model.start(REF, PLAIN);

        assertThat(model.getRows().get(0).purchasePriceProperty().get()).isEmpty();
        assertThat(model.categoryProperty().get()).isEqualTo(ArticleForm.NONE);
        assertThat(model.gapProperty().get()).isEqualTo("Pas d'écart");
        assertThat(model.offProperty().get()).isFalse();
    }

    @Test
    void aLineAlreadySortedComesBackWithItsParts() {
        ReceptionLine sorted = line(HAUTS, new BigDecimal("850.00"), new Cartons(2, 12),
                new Quantities(24, 24, 0, 16), List.of(
                        new ReceptionPart(UUID.randomUUID(), null, "Polo", "M", null, new BigDecimal("900.00"),
                                new BigDecimal("2000.00"), 10),
                        new ReceptionPart(UUID.randomUUID(), SHIRT.id(), "T-shirt", null, "Noir", null,
                                new BigDecimal("1500.00"), 6),
                        new ReceptionPart(UUID.randomUUID(), null, "Short", null, null, null, null, 1)));

        model.start(REF, sorted);

        assertThat(model.getRows()).hasSize(3);
        SortRow polo = model.getRows().get(0);
        assertThat(polo.isNew()).isTrue();
        assertThat(polo.nameProperty().get()).isEqualTo("Polo");
        assertThat(polo.sizeProperty().get()).isEqualTo("M");
        assertThat(polo.colourProperty().get()).isEmpty();
        assertThat(polo.purchasePriceProperty().get()).isEqualTo("900,00");
        assertThat(polo.salePriceProperty().get()).isEqualTo("2 000,00");
        assertThat(polo.quantityProperty().get()).isEqualTo("10");
        SortRow shirt = model.getRows().get(1);
        assertThat(shirt.isNew()).isFalse();
        assertThat(shirt.articleProperty().get().id()).isEqualTo(SHIRT.id());
        assertThat(shirt.articleProperty().get().name()).isEqualTo("T-shirt");
        assertThat(shirt.sizeProperty().get()).isEmpty();
        assertThat(shirt.colourProperty().get()).isEqualTo("Noir");
        assertThat(model.getRows().get(2).purchasePriceProperty().get()).isEmpty();
        assertThat(model.getRows().get(2).salePriceProperty().get()).isEmpty();
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 17 / 24 — reste 7");
    }

    @Test
    void startingAgainForgetsTheLinesOfTheTimeBefore() {
        model.start(REF, PLAIN);
        model.addRow();

        model.start(REF, PLAIN);

        assertThat(model.getRows()).hasSize(1);
    }

    @Test
    void theCountFollowsThePiecesPlacedAndThePiecesCounted() {
        model.start(REF, INVOICED);
        model.getRows().get(0).quantityProperty().set("10");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 10 / 24 — reste 14");

        model.countedProperty().set("10");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 10 / 10 — complet");
        assertThat(model.gapProperty().get()).isEqualTo("Écart -38 — il sera conservé");

        model.countedProperty().set("9");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 10 / 9 — trop");

        model.countedProperty().set("48");
        assertThat(model.gapProperty().get()).isEqualTo("Pas d'écart");
        assertThat(model.offProperty().get()).isFalse();

        model.countedProperty().set("50");
        assertThat(model.gapProperty().get()).isEqualTo("Écart +2 — il sera conservé");
    }

    @Test
    void theRestGoesToTheLastLineAndNeverBelowZero() {
        model.start(REF, PLAIN);
        model.getRows().get(0).quantityProperty().set("10");
        model.addRow();
        model.getRows().get(1).quantityProperty().set("5");

        model.putTheRestOnTheLastRow();
        assertThat(model.getRows().get(1).quantityProperty().get()).isEqualTo("14");

        model.getRows().get(0).quantityProperty().set("30");
        model.putTheRestOnTheLastRow();
        assertThat(model.getRows().get(1).quantityProperty().get()).isEqualTo("0");
    }

    @Test
    void removingTheOnlyLineLeavesAFreshOne() {
        model.start(REF, INVOICED);
        model.getRows().get(0).nameProperty().set("Polo");
        model.getRows().get(0).quantityProperty().set("5");

        model.remove(model.getRows().get(0));

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.getRows().get(0).nameProperty().get()).isEmpty();
        assertThat(model.getRows().get(0).purchasePriceProperty().get()).isEqualTo("850,00");
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 0 / 24 — reste 24");
    }

    @Test
    void removingOneLineOfSeveralKeepsTheOthers() {
        model.start(REF, PLAIN);
        model.getRows().get(0).quantityProperty().set("3");
        model.addRow();
        model.getRows().get(1).quantityProperty().set("7");

        model.remove(model.getRows().get(0));

        assertThat(model.getRows()).hasSize(1);
        assertThat(model.leftProperty().get()).isEqualTo("Réparti : 7 / 24 — reste 17");
    }

    @Test
    void theSortingIsSavedWithNewAndKnownArticlesAndTheEmptyLinesLeftOut() {
        model.whenSaved(saved::add);
        model.start(REF, INVOICED);
        SortRow polo = model.getRows().get(0);
        polo.nameProperty().set(" Polo ");
        polo.sizeProperty().set(" M ");
        polo.colourProperty().set(" Bleu ");
        polo.salePriceProperty().set("2 000");
        polo.quantityProperty().set("10");
        model.addRow();
        SortRow shirt = model.getRows().get(1);
        shirt.articleProperty().set(SHIRT);
        shirt.quantityProperty().set("6");
        model.addRow();

        model.save();

        assertThat(where).containsExactly(REF);
        assertThat(sent).containsExactly(new Sorting(HAUTS.id(), null, List.of(
                new SortedPart(null, "Polo", "M", "Bleu", new BigDecimal("850.00"), new BigDecimal("2000"), 10),
                new SortedPart(SHIRT.id(), null, null, null, null, null, 6))));
        assertThat(saved).hasSize(1);
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aCountMadeByHandIsSentAndTheScannedOneIsNot() {
        model.start(REF, INVOICED);
        model.countedProperty().set("22");
        model.categoryProperty().set(null);
        model.save();
        model.countedProperty().set("24");
        model.save();
        model.start(REF, line(null, null, new Cartons(0, 12), new Quantities(36, 36, 0, 0), List.of()));
        model.save();
        model.countedProperty().set("0");
        model.save();

        assertThat(sent).extracting(Sorting::countedQuantity).containsExactly(22, null, null, 0);
        assertThat(sent.get(0).categoryId()).isNull();
        assertThat(sent.get(0).parts()).isEmpty();
    }

    @Test
    void aNewArticleMaySkipItsPurchasePrice() {
        model.start(REF, PLAIN);
        SortRow polo = model.getRows().get(0);
        polo.nameProperty().set("Polo");
        polo.salePriceProperty().set("2000");
        polo.quantityProperty().set("1");

        model.save();

        assertThat(sent.get(0).parts()).containsExactly(
                new SortedPart(null, "Polo", null, null, null, new BigDecimal("2000"), 1));
    }

    @Test
    void eachMistakeIsRefusedWithoutAskingTheServer() {
        model.start(REF, PLAIN);
        SortRow row = model.getRows().get(0);
        row.quantityProperty().set("5");
        assertThat(refusalOf()).isEqualTo("Donnez un nom à l'article, ou choisissez-en un existant.");

        row.nameProperty().set("Polo");
        assertThat(refusalOf()).isEqualTo("Indiquez le prix de vente de « Polo ».");
        row.salePriceProperty().set("0");
        assertThat(refusalOf()).isEqualTo("Indiquez le prix de vente de « Polo ».");

        row.salePriceProperty().set("2000");
        row.purchasePriceProperty().set("cher");
        assertThat(refusalOf()).isEqualTo("Le prix d'achat de « Polo » n'est pas un montant.");

        row.purchasePriceProperty().set("");
        row.quantityProperty().set("0");
        assertThat(refusalOf()).isEqualTo("Indiquez le nombre de pièces de « Polo · Modèle unique ».");

        row.quantityProperty().set("5");
        model.addRow();
        SortRow again = model.getRows().get(1);
        again.nameProperty().set(" polo ");
        again.salePriceProperty().set("2000");
        again.quantityProperty().set("5");
        assertThat(refusalOf()).isEqualTo("« polo · Modèle unique » est saisi deux fois.");

        again.sizeProperty().set("M");
        again.quantityProperty().set("20");
        assertThat(refusalOf()).isEqualTo("Vous répartissez 25 pièces pour 24 comptées.");

        model.countedProperty().set("beaucoup");
        assertThat(refusalOf()).isEqualTo("Indiquez le nombre de pièces comptées, zéro ou plus.");

        assertThat(sent).isEmpty();
        assertThat(model.busyProperty().get()).isFalse();
    }

    @Test
    void aKnownArticleNeedsOnlyItsPiecesAndCannotBeTargetedTwiceWithTheSameVariant() {
        model.start(REF, PLAIN);
        SortRow first = model.getRows().get(0);
        first.articleProperty().set(SHIRT);
        assertThat(refusalOf()).isEqualTo("Indiquez le nombre de pièces de « T-shirt · Modèle unique ».");

        first.quantityProperty().set("5");
        first.sizeProperty().set("M");
        model.addRow();
        SortRow second = model.getRows().get(1);
        second.articleProperty().set(SHIRT);
        second.sizeProperty().set("m");
        second.quantityProperty().set("5");
        assertThat(refusalOf()).isEqualTo("« T-shirt · m » est saisi deux fois.");

        second.colourProperty().set("Noir");
        model.save();

        assertThat(sent).hasSize(1);
    }

    @Test
    void aNewArticleAndAKnownOneOfTheSameNameAreTwoTargets() {
        model.start(REF, PLAIN);
        SortRow known = model.getRows().get(0);
        known.articleProperty().set(SHIRT);
        known.quantityProperty().set("5");
        model.addRow();
        SortRow fresh = model.getRows().get(1);
        fresh.nameProperty().set("T-shirt");
        fresh.salePriceProperty().set("1500");
        fresh.quantityProperty().set("5");

        model.save();

        assertThat(sent).hasSize(1);
    }

    @Test
    void differentArticlesMayShareTheSameSizeAndColour() {
        ProductSummary other = new ProductSummary(UUID.randomUUID(), "JN-001", "Jean", null, null, BigDecimal.TEN,
                true, 0, 1);
        model.start(REF, PLAIN);
        fillNew(model.getRows().get(0), "Polo");
        model.addRow();
        fillNew(model.getRows().get(1), "Short");
        model.addRow();
        model.getRows().get(2).articleProperty().set(SHIRT);
        model.getRows().get(2).sizeProperty().set("M");
        model.getRows().get(2).quantityProperty().set("1");
        model.addRow();
        model.getRows().get(3).articleProperty().set(other);
        model.getRows().get(3).sizeProperty().set("M");
        model.getRows().get(3).quantityProperty().set("1");

        model.save();

        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(sent).hasSize(1);
    }

    private static void fillNew(SortRow row, String name) {
        row.nameProperty().set(name);
        row.sizeProperty().set("M");
        row.salePriceProperty().set("2000");
        row.quantityProperty().set("1");
    }

    @Test
    void everyPieceCountedCanBePlaced() {
        model.start(REF, PLAIN);
        SortRow row = model.getRows().get(0);
        row.articleProperty().set(SHIRT);
        row.quantityProperty().set("24");

        model.save();

        assertThat(sent).hasSize(1);
    }

    @Test
    void theSameRefusalIsSaidAgainWhenTheSameMistakeIsMadeAgain() {
        List<String> said = new ArrayList<>();
        model.start(REF, PLAIN);
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        model.countedProperty().set("");

        model.save();
        model.save();

        assertThat(said).containsExactly("Indiquez le nombre de pièces comptées, zéro ou plus.", "",
                "Indiquez le nombre de pièces comptées, zéro ou plus.");
    }

    @Test
    void aRefusalOfTheServerIsSaidAndForgottenAtTheNextSuccess() {
        model.whenSaved(saved::add);
        model.start(REF, PLAIN);
        refusal = "Cette réception est déjà validée.";

        model.save();

        assertThat(model.messageProperty().get()).isEqualTo("Cette réception est déjà validée.");
        assertThat(model.busyProperty().get()).isFalse();
        assertThat(saved).isEmpty();

        refusal = null;
        model.save();

        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(saved).hasSize(1);
    }

    @Test
    void choicesThatCannotBeReadAreSaid() {
        refusal = "Accès refusé.";

        model.start(REF, PLAIN);

        assertThat(model.messageProperty().get()).isEqualTo("Accès refusé.");
        assertThat(model.getArticles()).containsExactly(SortRow.NEW_ARTICLE);
    }

    @Test
    void aSecondClickWhileTheServerWorksSavesNothingMore() {
        LineSortViewModel slow = new LineSortViewModel(api, catalog, SESSION, waiting::add, Runnable::run);
        slow.start(REF, PLAIN);
        waiting.remove(0).run();

        slow.save();
        slow.save();

        assertThat(slow.busyProperty().get()).isTrue();
        assertThat(waiting).hasSize(1);
        waiting.get(0).run();
        assertThat(sent).hasSize(1);
        assertThat(slow.busyProperty().get()).isFalse();
    }

    @Test
    void nothingIsReportedBeforeTheScreenThreadTakesIt() {
        LineSortViewModel offScreen = new LineSortViewModel(api, catalog, SESSION, Runnable::run, waiting::add);
        offScreen.whenSaved(saved::add);
        offScreen.start(REF, PLAIN);
        assertThat(offScreen.getArticles()).containsExactly(SortRow.NEW_ARTICLE);
        waiting.remove(0).run();
        assertThat(offScreen.getArticles()).hasSize(2);

        offScreen.save();

        assertThat(saved).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(saved).hasSize(1);
    }

    private String refusalOf() {
        model.save();
        return model.messageProperty().get();
    }

    private static ReceptionLine line(Named category, BigDecimal purchasePrice, Cartons cartons,
            Quantities quantities, List<ReceptionPart> parts) {
        return new ReceptionLine(UUID.randomUUID(), ZARA, category, null,
                purchasePrice == null ? null : quantities.announced(), purchasePrice, cartons, List.of(), null,
                quantities, parts);
    }
}
