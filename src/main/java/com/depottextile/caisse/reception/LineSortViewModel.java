package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.LineRef;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ProductQuery;
import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.ReceptionPart;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.SortedPart;
import com.depottextile.caisse.api.Sorting;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.ArticleForm;
import com.depottextile.caisse.manage.WholeNumber;
import com.depottextile.caisse.money.Money;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class LineSortViewModel {

    private final ObservableList<SortRow> rows = FXCollections.observableArrayList();
    private final ObservableList<ProductSummary> articles = FXCollections.observableArrayList(SortRow.NEW_ARTICLE);
    private final ObservableList<Named> categories = FXCollections.observableArrayList(ArticleForm.NONE);
    private final ObjectProperty<Named> category = new SimpleObjectProperty<>(ArticleForm.NONE);
    private final StringProperty counted = new SimpleStringProperty("");
    private final StringProperty left = new SimpleStringProperty("");
    private final StringProperty gap = new SimpleStringProperty("");
    private final BooleanProperty off = new SimpleBooleanProperty(false);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final ReceptionApi api;
    private final CatalogApi catalog;
    private final Session session;
    private final Executor background;
    private final Executor screen;
    private LineRef ref;
    private ReceptionLine line;
    private Consumer<Reception> saved = reception -> { };

    public LineSortViewModel(ReceptionApi api, CatalogApi catalog, Session session, Executor background,
            Executor screen) {
        this.api = api;
        this.catalog = catalog;
        this.session = session;
        this.background = background;
        this.screen = screen;
        counted.addListener((property, before, now) -> count());
    }

    public void whenSaved(Consumer<Reception> action) {
        saved = action;
    }

    public ObservableList<SortRow> getRows() {
        return rows;
    }

    public ObservableList<ProductSummary> getArticles() {
        return articles;
    }

    public ObservableList<Named> getCategories() {
        return categories;
    }

    public ObjectProperty<Named> categoryProperty() {
        return category;
    }

    public StringProperty countedProperty() {
        return counted;
    }

    public StringProperty leftProperty() {
        return left;
    }

    public StringProperty gapProperty() {
        return gap;
    }

    public BooleanProperty offProperty() {
        return off;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public void start(LineRef where, ReceptionLine sorted) {
        ref = where;
        line = sorted;
        rows.clear();
        category.set(sorted.category() == null ? ArticleForm.NONE : sorted.category());
        counted.set(String.valueOf(sorted.quantities().real()));
        sorted.parts().forEach(part -> rows.add(rowOf(part)));
        if (rows.isEmpty()) {
            addRow();
        }
        count();
        background.execute(this::readChoices);
    }

    public void addRow() {
        SortRow row = listened(new SortRow());
        if (line.purchasePrice() != null) {
            row.purchasePriceProperty().set(Money.typed(line.purchasePrice()));
        }
        rows.add(row);
    }

    public void remove(SortRow row) {
        rows.remove(row);
        if (rows.isEmpty()) {
            addRow();
        }
        count();
    }

    public void putTheRestOnTheLastRow() {
        SortRow last = rows.get(rows.size() - 1);
        int others = rows.stream().filter(row -> row != last).mapToInt(SortRow::pieces).sum();
        last.quantityProperty().set(String.valueOf(Math.max(0, total() - others)));
    }

    public void save() {
        if (busy.get()) {
            return;
        }
        OptionalInt real = WholeNumber.parse(counted.get());
        List<SortRow> filled = rows.stream().filter(row -> !row.isEmpty()).collect(Collectors.toList());
        Optional<String> flaw = real.isEmpty() ? Optional.of(Texts.get("sort.counted-required"))
                : flawOf(filled, real.getAsInt());
        flaw.ifPresent(this::refuse);
        if (flaw.isPresent()) {
            return;
        }
        Integer byHand = real.getAsInt() == uncounted() ? null : Integer.valueOf(real.getAsInt());
        Sorting sorting = new Sorting(category.get() == null ? null : category.get().id(), byHand,
                filled.stream().map(LineSortViewModel::partOf).collect(Collectors.toList()));
        busy.set(true);
        background.execute(() -> send(sorting));
    }

    private int uncounted() {
        return line.cartons().count() > 0 ? line.cartons().pieces() : line.quantities().announced();
    }

    private static Optional<String> flawOf(List<SortRow> filled, int real) {
        Set<String> seen = new HashSet<>();
        for (SortRow row : filled) {
            Optional<String> flaw = row.flaw();
            if (flaw.isEmpty() && !seen.add(row.target())) {
                flaw = Optional.of(Texts.get("sort.row.twice", row.label()));
            }
            if (flaw.isPresent()) {
                return flaw;
            }
        }
        int sum = filled.stream().mapToInt(SortRow::pieces).sum();
        return sum > real ? Optional.of(Texts.get("sort.too-many", sum, real)) : Optional.empty();
    }

    private static SortedPart partOf(SortRow row) {
        String size = SortRow.orNothing(row.sizeProperty().get());
        String colour = SortRow.orNothing(row.colourProperty().get());
        if (!row.isNew()) {
            return new SortedPart(row.articleProperty().get().id(), null, size, colour, null, null, row.pieces());
        }
        return new SortedPart(null, row.nameProperty().get().trim(), size, colour, row.purchase(),
                Money.parse(row.salePriceProperty().get()).orElseThrow(), row.pieces());
    }

    private SortRow rowOf(ReceptionPart part) {
        SortRow row = listened(new SortRow());
        if (part.productId() != null) {
            row.articleProperty().set(new ProductSummary(part.productId(), null, part.productName(), null, null,
                    part.salePrice(), true, 0, 0));
        } else {
            row.nameProperty().set(part.productName());
            row.salePriceProperty().set(part.salePrice() == null ? "" : Money.typed(part.salePrice()));
            row.purchasePriceProperty().set(part.purchasePrice() == null ? "" : Money.typed(part.purchasePrice()));
        }
        row.sizeProperty().set(part.size() == null ? "" : part.size());
        row.colourProperty().set(part.colour() == null ? "" : part.colour());
        row.quantityProperty().set(String.valueOf(part.quantity()));
        return row;
    }

    private SortRow listened(SortRow row) {
        row.quantityProperty().addListener((property, before, now) -> count());
        return row;
    }

    private int total() {
        return WholeNumber.parse(counted.get()).orElse(0);
    }

    private void count() {
        if (line == null) {
            return;
        }
        int placed = rows.stream().mapToInt(SortRow::pieces).sum();
        int rest = total() - placed;
        String state = rest < 0 ? Texts.get("manage.split.left.over")
                : rest == 0 ? Texts.get("manage.split.left.none") : Texts.get("sort.left.some", rest);
        left.set(Texts.get("manage.split.left", placed, total(), state));
        int difference = total() - line.quantities().announced();
        off.set(difference != 0);
        gap.set(difference == 0 ? Texts.get("sort.gap.none")
                : Texts.get("sort.gap.some", ReceptionLines.signed(difference)));
    }

    private void readChoices() {
        try {
            List<ProductSummary> found = new ArrayList<>(List.of(SortRow.NEW_ARTICLE));
            found.addAll(catalog.products(session, new ProductQuery("", null, false)));
            List<Named> names = new ArrayList<>(List.of(ArticleForm.NONE));
            names.addAll(catalog.names(session, NameKind.CATEGORY));
            screen.execute(() -> {
                articles.setAll(found);
                categories.setAll(names);
            });
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    private void send(Sorting sorting) {
        try {
            Reception now = api.sort(session, ref, sorting);
            screen.execute(() -> {
                busy.set(false);
                message.set("");
                saved.accept(now);
            });
        } catch (ApiException refusal) {
            screen.execute(() -> {
                busy.set(false);
                refuse(refusal.getMessage());
            });
        }
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
