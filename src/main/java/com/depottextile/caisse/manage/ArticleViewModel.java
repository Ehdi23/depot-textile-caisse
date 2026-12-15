package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.StockMove;
import com.depottextile.caisse.i18n.Texts;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.MissingResourceException;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class ArticleViewModel {

    private static final DateTimeFormatter DAY_AND_HOUR =
            DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.of("Africa/Algiers"));

    private final ObjectProperty<Product> product = new SimpleObjectProperty<>();
    private final ObservableList<VariantRow> variants = FXCollections.observableArrayList();
    private final ObjectProperty<VariantRow> selected = new SimpleObjectProperty<>();
    private final ObservableList<StockMove> moves = FXCollections.observableArrayList();
    private final StringProperty total = new SimpleStringProperty("0");
    private final StringProperty message = new SimpleStringProperty("");
    private final CatalogApi api;
    private final Session session;
    private final UUID storeId;
    private final Executor background;
    private final Executor screen;
    private Object latest;

    public ArticleViewModel(CatalogApi api, Session session, UUID storeId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.storeId = storeId;
        this.background = background;
        this.screen = screen;
        selected.addListener((property, before, now) -> readMovesOf(now));
    }

    public ObjectProperty<Product> productProperty() {
        return product;
    }

    public ObservableList<VariantRow> getVariants() {
        return variants;
    }

    public ObjectProperty<VariantRow> selectedProperty() {
        return selected;
    }

    public ObservableList<StockMove> getMoves() {
        return moves;
    }

    public StringProperty totalProperty() {
        return total;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public void open(UUID productId) {
        Object turn = new Object();
        latest = turn;
        show(null, List.of());
        background.execute(() -> read(turn, productId));
    }

    public static String when(StockMove move) {
        return DAY_AND_HOUR.format(move.occurredAt());
    }

    public static String kind(StockMove move) {
        try {
            return Texts.get("manage.move." + move.type());
        } catch (MissingResourceException unknownKind) {
            return move.type();
        }
    }

    public static String signed(StockMove move) {
        return move.quantity() > 0 ? "+" + move.quantity() : String.valueOf(move.quantity());
    }

    private void read(Object turn, UUID productId) {
        try {
            Product found = api.product(session, productId);
            List<VariantRow> rows = found.variants().stream()
                    .map(variant -> new VariantRow(variant, api.stockOfVariant(session, variant.id()).in(storeId)))
                    .collect(Collectors.toList());
            screen.execute(() -> {
                if (turn == latest) {
                    show(found, rows);
                    message.set("");
                }
            });
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    private void show(Product found, List<VariantRow> rows) {
        product.set(found);
        variants.setAll(rows);
        total.set(String.valueOf(rows.stream().filter(row -> row.variant().active())
                .mapToInt(VariantRow::quantity).sum()));
        selected.set(rows.isEmpty() ? null : rows.get(0));
    }

    private void readMovesOf(VariantRow row) {
        moves.clear();
        if (row != null) {
            background.execute(() -> readMoves(row));
        }
    }

    private void readMoves(VariantRow row) {
        try {
            List<StockMove> found = api.movements(session, row.variant().id(), storeId);
            screen.execute(() -> {
                if (row.equals(selected.get())) {
                    moves.setAll(found);
                }
            });
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
