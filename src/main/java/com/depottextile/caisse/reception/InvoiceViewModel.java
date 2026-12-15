package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.InvoiceFile;
import com.depottextile.caisse.api.InvoiceLine;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ReadLine;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class InvoiceViewModel {

    private final ObservableList<InvoiceRow> rows = FXCollections.observableArrayList();
    private final ObservableList<String> brands = FXCollections.observableArrayList();
    private final ObservableList<String> categories = FXCollections.observableArrayList();
    private final StringProperty summary = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final ReceptionApi api;
    private final KnownNames names;
    private final Session session;
    private final Executor background;
    private final Executor screen;
    private UUID receptionId;
    private Consumer<Reception> validated = reception -> { };

    public InvoiceViewModel(ReceptionApi api, CatalogApi catalog, Session session, Executor background,
            Executor screen) {
        this.api = api;
        this.names = new KnownNames(catalog, session);
        this.session = session;
        this.background = background;
        this.screen = screen;
    }

    private record Typed(String label, String brand, String category, int quantity, BigDecimal price) {
    }

    public void whenValidated(Consumer<Reception> action) {
        validated = action;
    }

    public ObservableList<InvoiceRow> getRows() {
        return rows;
    }

    public ObservableList<String> getBrands() {
        return brands;
    }

    public ObservableList<String> getCategories() {
        return categories;
    }

    public StringProperty summaryProperty() {
        return summary;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public StringProperty noticeProperty() {
        return notice;
    }

    public void open(UUID id) {
        receptionId = id;
        rows.clear();
        addRow();
        background.execute(this::read);
    }

    private void read() {
        try {
            Reception found = api.reception(session, receptionId);
            List<Named> foundBrands = names.read(NameKind.BRAND);
            List<Named> foundCategories = names.read(NameKind.CATEGORY);
            screen.execute(() -> {
                brands.setAll(foundBrands.stream().map(Named::name).collect(Collectors.toList()));
                categories.setAll(foundCategories.stream().map(Named::name).collect(Collectors.toList()));
                show(found);
            });
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    public void propose(InvoiceFile file) {
        if (file.wasRead() && !file.lines().isEmpty()) {
            rows.clear();
            file.lines().forEach(this::propose);
        }
    }

    private void propose(ReadLine line) {
        addRow();
        InvoiceRow row = rows.get(rows.size() - 1);
        String label = line.label() == null ? "" : line.label();
        row.labelProperty().set(label);
        row.brandProperty().set(brands.stream()
                .filter(known -> label.toLowerCase(Locale.ROOT).contains(known.toLowerCase(Locale.ROOT)))
                .findFirst().orElse(""));
        row.quantityProperty().set(line.quantity() == null ? "" : String.valueOf(line.quantity()));
        row.priceProperty().set(line.purchasePrice() == null ? "" : Money.typed(line.purchasePrice()));
        row.doubtfulProperty().set(line.doubtful());
    }

    public void confirm(InvoiceRow row) {
        row.doubtfulProperty().set(false);
    }

    public void addRow() {
        InvoiceRow row = new InvoiceRow();
        row.quantityProperty().addListener((property, before, now) -> count());
        row.priceProperty().addListener((property, before, now) -> count());
        rows.add(row);
        count();
    }

    public void remove(InvoiceRow row) {
        rows.remove(row);
        if (rows.isEmpty()) {
            addRow();
        }
        count();
    }

    public void validate() {
        if (busy.get()) {
            return;
        }
        List<InvoiceRow> filled = rows.stream().filter(row -> !row.isEmpty()).collect(Collectors.toList());
        Optional<String> flaw = filled.stream().map(InvoiceRow::flaw).flatMap(Optional::stream).findFirst();
        flaw.ifPresent(this::refuse);
        if (flaw.isPresent()) {
            return;
        }
        List<Typed> typed = filled.stream().map(row -> new Typed(row.labelProperty().get().trim(),
                row.brandProperty().get(), row.categoryProperty().get(), row.pieces(), row.amount().orElseThrow()))
                .collect(Collectors.toList());
        busy.set(true);
        background.execute(() -> send(typed));
    }

    private void send(List<Typed> typed) {
        try {
            List<InvoiceLine> lines = typed.stream().map(row -> new InvoiceLine(
                    row.label().isEmpty() ? null : row.label(), names.idOf(NameKind.BRAND, row.brand()),
                    names.idOrNothing(NameKind.CATEGORY, row.category()), row.quantity(), row.price()))
                    .collect(Collectors.toList());
            Reception now = api.setInvoice(session, receptionId, lines);
            screen.execute(() -> {
                busy.set(false);
                message.set("");
                notice.set("");
                notice.set(Texts.get("invoice.validated", lines.size()));
                validated.accept(now);
            });
        } catch (ApiException refusal) {
            screen.execute(() -> {
                busy.set(false);
                refuse(refusal.getMessage());
            });
        }
    }

    private void show(Reception found) {
        List<ReceptionLine> invoiced = found.lines().stream().filter(line -> line.expectedQuantity() != null)
                .collect(Collectors.toList());
        if (!invoiced.isEmpty()) {
            rows.clear();
            invoiced.forEach(line -> {
                addRow();
                InvoiceRow row = rows.get(rows.size() - 1);
                row.labelProperty().set(line.invoiceLabel() == null ? "" : line.invoiceLabel());
                row.brandProperty().set(line.brand().name());
                row.categoryProperty().set(line.category() == null ? "" : line.category().name());
                row.quantityProperty().set(String.valueOf(line.expectedQuantity()));
                row.priceProperty().set(line.purchasePrice() == null ? "" : Money.typed(line.purchasePrice()));
            });
        }
    }

    private void count() {
        List<InvoiceRow> filled = rows.stream().filter(row -> !row.isEmpty()).collect(Collectors.toList());
        int pieces = filled.stream().mapToInt(InvoiceRow::pieces).sum();
        BigDecimal total = filled.stream()
                .map(row -> row.amount().orElse(BigDecimal.ZERO).multiply(BigDecimal.valueOf(row.pieces())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        summary.set(Texts.get("invoice.summary", filled.size(), pieces, Money.format(total)));
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
