package com.depottextile.caisse.manage;

import static org.assertj.core.api.Assertions.assertThat;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ProductQuery;
import com.depottextile.caisse.api.ProductStock;
import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.UnusedCatalogApi;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javafx.collections.ListChangeListener;
import org.junit.jupiter.api.Test;

class ArticlesViewModelTest {

    private static final Session SESSION = new Session("jeton", null, null);
    private static final UUID STORE = UUID.randomUUID();
    private static final Named HAUTS = new Named(UUID.randomUUID(), "Hauts");
    private static final Named ROBES = new Named(UUID.randomUUID(), "Robes");
    private static final ProductSummary ROBE = product("RB-001", "Robe d'été", null, 2);
    private static final ProductSummary JEAN = product("JN-001", "Jean droit", "Sahara", 1);

    private final FakeCatalog catalog = new FakeCatalog();
    private final List<Runnable> waiting = new ArrayList<>();
    private final ArticlesViewModel model = new ArticlesViewModel(catalog, SESSION, STORE, Runnable::run,
            Runnable::run);

    @Test
    void openingShowsTheArticlesOnSaleWithTheirStockAndTheCategoriesToFilterBy() {
        catalog.products.addAll(List.of(ROBE, JEAN));
        catalog.stock.add(new ProductStock(JEAN.id(), 10, 4));
        catalog.categories.addAll(List.of(HAUTS, ROBES));

        model.load();

        assertThat(catalog.asked).containsExactly(new ProductQuery("", null, false));
        assertThat(catalog.stores).containsExactly(STORE);
        assertThat(catalog.stockAsked).containsExactly(List.of(ROBE.id(), JEAN.id()));
        assertThat(model.getArticles()).containsExactly(new ArticleRow(ROBE, Optional.empty()),
                new ArticleRow(JEAN, Optional.of(new ProductStock(JEAN.id(), 10, 4))));
        assertThat(model.getCategories()).containsExactly(ArticlesViewModel.EVERY_CATEGORY, HAUTS, ROBES);
        assertThat(model.categoryProperty().get()).isEqualTo(ArticlesViewModel.EVERY_CATEGORY);
        assertThat(model.messageProperty().get()).isEmpty();
        assertThat(model.hintProperty().get()).isEmpty();
    }

    @Test
    void typingChoosingACategoryOrAskingForTheInactiveOnesAsksAgain() {
        model.load();
        catalog.asked.clear();

        model.searchProperty().set("robe");
        model.categoryProperty().set(ROBES);
        model.withInactiveProperty().set(true);

        assertThat(catalog.asked).containsExactly(new ProductQuery("robe", null, false),
                new ProductQuery("robe", ROBES.id(), false), new ProductQuery("robe", ROBES.id(), true));
    }

    @Test
    void theStockIsNotAskedWhenNoArticleMatches() {
        model.load();

        assertThat(catalog.stockAsked).isEmpty();
        assertThat(model.getArticles()).isEmpty();
    }

    @Test
    void theCategoriesAlreadyShownAreKeptSoThatTheChoiceMadeStays() {
        catalog.categories.addAll(List.of(HAUTS, ROBES));
        model.load();
        model.categoryProperty().set(ROBES);
        List<Named> shown = new ArrayList<>();
        model.getCategories().addListener((ListChangeListener<Named>) change ->
                shown.addAll(change.getList()));

        model.load();

        assertThat(shown).isEmpty();
        assertThat(model.categoryProperty().get()).isEqualTo(ROBES);
    }

    @Test
    void aNewCategoryAppearsAtTheNextLoad() {
        catalog.categories.add(HAUTS);
        model.load();
        catalog.categories.add(ROBES);

        model.load();

        assertThat(model.getCategories()).containsExactly(ArticlesViewModel.EVERY_CATEGORY, HAUTS, ROBES);
    }

    @Test
    void aFullPageWarnsThatMoreArticlesExist() {
        catalog.products.addAll(Collections.nCopies(CatalogApi.MOST, ROBE));

        model.load();

        assertThat(model.hintProperty().get())
                .isEqualTo("Seuls les 200 premiers articles sont affichés : précisez la recherche.");

        catalog.products.remove(0);
        model.load();

        assertThat(model.hintProperty().get()).isEmpty();
    }

    @Test
    void aRefusalKeepsTheListAndSaysWhyEvenTwiceInARow() {
        catalog.products.add(ROBE);
        model.load();
        List<String> said = new ArrayList<>();
        model.messageProperty().addListener((property, before, now) -> said.add(now));
        catalog.refusal = "Le serveur de la boutique ne répond pas.";

        model.load();
        model.load();

        assertThat(model.getArticles()).hasSize(1);
        assertThat(said).containsExactly("Le serveur de la boutique ne répond pas.", "",
                "Le serveur de la boutique ne répond pas.");

        catalog.refusal = null;
        model.load();

        assertThat(model.messageProperty().get()).isEmpty();
    }

    @Test
    void anAnswerThatArrivesAfterANewerQuestionIsDropped() {
        catalog.products.add(ROBE);
        ArticlesViewModel slow = new ArticlesViewModel(catalog, SESSION, STORE, waiting::add, Runnable::run);
        slow.load();
        slow.searchProperty().set("jean");
        catalog.products.clear();
        waiting.get(1).run();
        catalog.products.add(ROBE);

        waiting.get(0).run();

        assertThat(slow.getArticles()).isEmpty();
    }

    @Test
    void nothingIsShownBeforeTheScreenThreadTakesIt() {
        catalog.products.add(ROBE);

        ArticlesViewModel offScreen = new ArticlesViewModel(catalog, SESSION, STORE, Runnable::run, waiting::add);
        offScreen.load();

        assertThat(offScreen.getArticles()).isEmpty();
        waiting.forEach(Runnable::run);
        assertThat(offScreen.getArticles()).hasSize(1);
    }

    @Test
    void anArticleIsDescribedByItsBrandAndItsNumberOfVariants() {
        assertThat(ArticlesViewModel.describe(JEAN)).isEqualTo("Sahara · 1 variante");
        assertThat(ArticlesViewModel.describe(ROBE)).isEqualTo("Sans marque · 2 variantes");
    }

    private static ProductSummary product(String reference, String name, String brand, int variants) {
        return new ProductSummary(UUID.randomUUID(), reference, name, "Robes", brand, new BigDecimal("3800.00"),
                true, 2, variants);
    }

    private static final class FakeCatalog extends UnusedCatalogApi {

        private final List<ProductSummary> products = new ArrayList<>();
        private final List<ProductStock> stock = new ArrayList<>();
        private final List<Named> categories = new ArrayList<>();
        private final List<ProductQuery> asked = new ArrayList<>();
        private final List<UUID> stores = new ArrayList<>();
        private final List<List<UUID>> stockAsked = new ArrayList<>();
        private String refusal;

        @Override
        public List<ProductSummary> products(Session session, ProductQuery query) {
            if (refusal != null) {
                throw new ApiException(refusal);
            }
            asked.add(query);
            return List.copyOf(products);
        }

        @Override
        public List<Named> names(Session session, NameKind kind) {
            return kind == NameKind.CATEGORY ? List.copyOf(categories) : List.of(new Named(null, "une marque"));
        }

        @Override
        public List<ProductStock> stockOf(Session session, UUID storeId, List<UUID> productIds) {
            stores.add(storeId);
            stockAsked.add(productIds);
            return List.copyOf(stock);
        }
    }
}
