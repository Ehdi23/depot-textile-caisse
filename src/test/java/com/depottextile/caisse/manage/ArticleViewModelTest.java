package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.StockMove;
import com.depottextile.caisse.api.StoreStock;
import com.depottextile.caisse.api.UnusedCatalogApi;
import com.depottextile.caisse.api.Variant;
import com.depottextile.caisse.api.VariantStock;
import com.depottextile.caisse.manage.ArticleRow.StockLevel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ArticleViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID STORE = UUID.randomUUID();
    private static final Variant M_NOIR = new Variant(UUID.randomUUID(), "TS-M-N", "M", "Noir", "613", true);
    private static final Variant L = new Variant(UUID.randomUUID(), "TS-L", "L", null, null, true);
    private static final Variant STOPPED = new Variant(UUID.randomUUID(), "TS-X", null, null, null, false);
    private static final Product SHIRT = new Product(UUID.randomUUID(), "TS-001", "T-shirt", "Coton",
            new Named(UUID.randomUUID(), "Hauts"), null, new BigDecimal("800.00"), new BigDecimal("1500.00"), 3, true,
            List.of(M_NOIR, L, STOPPED));
    private static final StockMove SOLD = new StockMove(UUID.randomUUID(), "SALE", -1, 12,
            Instant.parse("2026-12-14T09:42:00Z"), null);
    private static final StockMove COUNTED = new StockMove(UUID.randomUUID(), "CORRECTION", 2, 6,
            Instant.parse("2026-07-14T16:05:00Z"), "Inventaire");

    private final FakeCatalog catalog = new FakeCatalog();
    private final List<Runnable> waiting = new ArrayList<>();
    private final ArticleViewModel model = new ArticleViewModel(catalog, SESSION, STORE, Runnable::run,
            Runnable::run);

    @Test
    void openingAnArticleShowsItsVariantsWithTheirStockHereAndTheMovementsOfTheFirstOne() {
        catalog.quantities.put(M_NOIR.id(), 12);
        catalog.quantities.put(L.id(), 3);
        catalog.moves.put(M_NOIR.id(), List.of(SOLD));

        model.open(SHIRT.id());

        assertThat(model.productProperty().get()).isEqualTo(SHIRT);
        assertThat(model.getVariants()).containsExactly(new VariantRow(M_NOIR, 12), new VariantRow(L, 3),
                new VariantRow(STOPPED, 0));
        assertThat(model.selectedProperty().get()).isEqualTo(new VariantRow(M_NOIR, 12));
        assertThat(model.getMoves()).containsExactly(SOLD);
        assertThat(catalog.movesAsked).containsExactly(STORE);
        assertThat(model.totalProperty().get()).isEqualTo("15");
        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void theTotalLeavesOutTheVariantsThatAreNoLongerSold() {
        catalog.quantities.put(M_NOIR.id(), 2);
        catalog.quantities.put(STOPPED.id(), 40);

        model.open(SHIRT.id());

        assertThat(model.totalProperty().get()).isEqualTo("2");
    }

    @Test
    void choosingAnotherVariantShowsItsMovements() {
        catalog.moves.put(M_NOIR.id(), List.of(SOLD));
        catalog.moves.put(L.id(), List.of(COUNTED));
        model.open(SHIRT.id());

        model.selectedProperty().set(model.getVariants().get(1));

        assertThat(model.getMoves()).containsExactly(COUNTED);
    }

    @Test
    void noVariantChosenShowsNoMovement() {
        catalog.moves.put(M_NOIR.id(), List.of(SOLD));
        model.open(SHIRT.id());

        model.selectedProperty().set(null);

        assertThat(model.getMoves()).isEmpty();
    }

    @Test
    void openingAnotherArticleForgetsTheFirstOneUntilTheAnswerIsThere() {
        ArticleViewModel slow = new ArticleViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);
        catalog.moves.put(M_NOIR.id(), List.of(SOLD));
        slow.open(SHIRT.id());
        waiting.remove(0).run();
        waiting.remove(0).run();
        assertThat(slow.getMoves()).hasSize(1);

        slow.open(SHIRT.id());

        assertThat(slow.productProperty().get()).isNull();
        assertThat(slow.getVariants()).isEmpty();
        assertThat(slow.getMoves()).isEmpty();
        assertThat(slow.totalProperty().get()).isEqualTo("0");
    }

    @Test
    void anAnswerThatArrivesAfterANewerQuestionIsDropped() {
        ArticleViewModel slow = new ArticleViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);
        slow.open(SHIRT.id());
        slow.open(UUID.randomUUID());

        waiting.get(0).run();

        assertThat(slow.productProperty().get()).isNull();
    }

    @Test
    void theMovementsOfAVariantLeftBehindAreDropped() {
        ArticleViewModel slow = new ArticleViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);
        catalog.moves.put(M_NOIR.id(), List.of(SOLD));
        catalog.moves.put(L.id(), List.of(COUNTED));
        slow.open(SHIRT.id());
        waiting.remove(0).run();
        slow.selectedProperty().set(slow.getVariants().get(1));

        waiting.get(0).run();
        assertThat(slow.getMoves()).isEmpty();
        waiting.get(1).run();

        assertThat(slow.getMoves()).containsExactly(COUNTED);
    }

    @Test
    void aRefusalIsSaidEvenTwiceInARowAndThenForgotten() {
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        catalog.refusal = "Produit introuvable.";

        model.open(SHIRT.id());
        model.open(SHIRT.id());

        assertThat(said).containsExactly("Produit introuvable.", "", "Produit introuvable.");

        catalog.refusal = null;
        model.open(SHIRT.id());

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void aRefusalOnTheMovementsIsSaidToo() {
        model.open(SHIRT.id());
        catalog.refusal = "Accès refusé.";

        model.selectedProperty().set(model.getVariants().get(1));

        assertThat(model.messageProperty().get()).isEqualTo("Accès refusé.");
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        ArticleViewModel offScreen = new ArticleViewModel(catalog, SESSION, STORE, Runnable::run, waiting::add);

        offScreen.open(SHIRT.id());

        assertThat(offScreen.productProperty().get()).isNull();
        waiting.remove(0).run();
        assertThat(offScreen.productProperty().get()).isEqualTo(SHIRT);
        assertThat(offScreen.getMoves()).isEmpty();
    }

    @Test
    void aVariantIsNamedByItsSizeAndColour() {
        assertThat(new VariantRow(M_NOIR, 1).name()).isEqualTo("M · Noir");
        assertThat(new VariantRow(L, 1).name()).isEqualTo("L");
        assertThat(new VariantRow(STOPPED, 1).name()).isEqualTo("Modèle unique");
    }

    @Test
    void aVariantOnSaleIsMarkedWhenItsStockIsLowOrEmpty() {
        assertThat(new VariantRow(M_NOIR, 0).level(3)).isEqualTo(StockLevel.OUT);
        assertThat(new VariantRow(M_NOIR, 3).level(3)).isEqualTo(StockLevel.LOW);
        assertThat(new VariantRow(M_NOIR, 4).level(3)).isEqualTo(StockLevel.FINE);
        assertThat(new VariantRow(STOPPED, 0).level(3)).isEqualTo(StockLevel.UNKNOWN);
    }

    @Test
    void aMovementIsDescribedWithItsDateItsKindAndItsSignedQuantity() {
        assertThat(ArticleViewModel.when(SOLD)).isEqualTo("14/12 10:42");
        assertThat(ArticleViewModel.when(COUNTED)).isEqualTo("14/07 17:05");
        assertThat(ArticleViewModel.kind(SOLD)).isEqualTo("Vente");
        assertThat(ArticleViewModel.kind(COUNTED)).isEqualTo("Correction");
        assertThat(ArticleViewModel.signed(SOLD)).isEqualTo("-1");
        assertThat(ArticleViewModel.signed(COUNTED)).isEqualTo("+2");
        assertThat(ArticleViewModel.kind(new StockMove(null, "LATER_KIND", 0, 0, null, null)))
                .isEqualTo("LATER_KIND");
        assertThat(ArticleViewModel.signed(new StockMove(null, "SALE", 0, 0, null, null))).isEqualTo("0");
    }

    private final class FakeCatalog extends UnusedCatalogApi {

        private final Map<UUID, Integer> quantities = new HashMap<>();
        private final Map<UUID, List<StockMove>> moves = new HashMap<>();
        private final List<UUID> movesAsked = new ArrayList<>();
        private String refusal;

        @Override
        public Product product(Session session, UUID id) {
            refuseIfAsked();
            return id.equals(SHIRT.id()) ? SHIRT : null;
        }

        @Override
        public VariantStock stockOfVariant(Session session, UUID variantId) {
            return new VariantStock(variantId, 99, List.of(new StoreStock(UUID.randomUUID(), 50),
                    new StoreStock(STORE, quantities.getOrDefault(variantId, 0))));
        }

        @Override
        public List<StockMove> movements(Session session, UUID variantId, UUID storeId) {
            refuseIfAsked();
            movesAsked.add(storeId);
            return moves.getOrDefault(variantId, List.of());
        }

        private void refuseIfAsked() {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
        }
    }
}
