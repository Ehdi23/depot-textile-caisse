package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ProductQuery;
import com.depottextile.caisse.api.ProductStock;
import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class ArticlesViewModel {

    public static final Named EVERY_CATEGORY = new Named(null, Texts.get("manage.articles.every-category"));

    private final ObservableList<ArticleRow> articles = FXCollections.observableArrayList();
    private final ObservableList<Named> categories = FXCollections.observableArrayList(EVERY_CATEGORY);
    private final StringProperty search = new SimpleStringProperty("");
    private final ObjectProperty<Named> category = new SimpleObjectProperty<>(EVERY_CATEGORY);
    private final BooleanProperty withInactive = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty hint = new SimpleStringProperty("");
    private final CatalogApi api;
    private final Session session;
    private final UUID storeId;
    private final Executor background;
    private final Executor screen;
    private Object latest;

    public ArticlesViewModel(CatalogApi api, Session session, UUID storeId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.storeId = storeId;
        this.background = background;
        this.screen = screen;
        search.addListener((property, before, now) -> load());
        category.addListener((property, before, now) -> load());
        withInactive.addListener((property, before, now) -> load());
    }

    public ObservableList<ArticleRow> getArticles() {
        return articles;
    }

    public ObservableList<Named> getCategories() {
        return categories;
    }

    public StringProperty searchProperty() {
        return search;
    }

    public ObjectProperty<Named> categoryProperty() {
        return category;
    }

    public BooleanProperty withInactiveProperty() {
        return withInactive;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public StringProperty hintProperty() {
        return hint;
    }

    public void load() {
        Object turn = new Object();
        latest = turn;
        ProductQuery query = new ProductQuery(search.get(), category.get().id(), withInactive.get());
        background.execute(() -> read(turn, query));
    }

    public static String describe(ProductSummary product) {
        String brand = product.brandName() == null ? Texts.get("manage.articles.no-brand") : product.brandName();
        return Texts.get("manage.articles.detail", brand, product.variantCount());
    }

    private void read(Object turn, ProductQuery query) {
        try {
            List<Named> names = new ArrayList<>(List.of(EVERY_CATEGORY));
            names.addAll(api.names(session, NameKind.CATEGORY));
            List<ArticleRow> rows = rowsOf(api.products(session, query));
            screen.execute(() -> show(turn, names, rows));
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    private List<ArticleRow> rowsOf(List<ProductSummary> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = products.stream().map(ProductSummary::id).collect(Collectors.toList());
        Map<UUID, ProductStock> stock = api.stockOf(session, storeId, ids).stream()
                .collect(Collectors.toMap(ProductStock::productId, Function.identity()));
        return products.stream()
                .map(product -> new ArticleRow(product, Optional.ofNullable(stock.get(product.id()))))
                .collect(Collectors.toList());
    }

    private void show(Object turn, List<Named> names, List<ArticleRow> rows) {
        if (turn != latest) {
            return;
        }
        if (!categories.equals(names)) {
            categories.setAll(names);
        }
        articles.setAll(rows);
        hint.set(rows.size() < CatalogApi.MOST ? "" : Texts.get("manage.articles.truncated", CatalogApi.MOST));
        message.set("");
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
