package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.SplitPart;
import com.depottextile.caisse.api.StockSplit;
import com.depottextile.caisse.i18n.Texts;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class SplitViewModel {

    private final ObservableList<SplitRow> rows = FXCollections.observableArrayList();
    private final StringProperty left = new SimpleStringProperty("");
    private final BooleanProperty tooMany = new SimpleBooleanProperty(false);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final CatalogApi api;
    private final Session session;
    private final UUID storeId;
    private final Executor background;
    private final Executor screen;
    private VariantRow lot;
    private UUID requestId;
    private Runnable done = () -> { };

    public SplitViewModel(CatalogApi api, Session session, UUID storeId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.storeId = storeId;
        this.background = background;
        this.screen = screen;
    }

    public void whenDone(Runnable action) {
        done = action;
    }

    public ObservableList<SplitRow> getRows() {
        return rows;
    }

    public StringProperty leftProperty() {
        return left;
    }

    public BooleanProperty tooManyProperty() {
        return tooMany;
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

    public void start(VariantRow source) {
        lot = source;
        requestId = UUID.randomUUID();
        rows.clear();
        addRow();
        addRow();
    }

    public void addRow() {
        SplitRow row = new SplitRow();
        row.quantityProperty().addListener((property, before, now) -> count());
        rows.add(row);
        count();
    }

    public void remove(SplitRow row) {
        if (rows.size() == 1) {
            row.clear();
        } else {
            rows.remove(row);
        }
        count();
    }

    public void split() {
        if (busy.get()) {
            return;
        }
        List<SplitRow> filled = rows.stream().filter(row -> !row.isEmpty()).collect(Collectors.toList());
        Optional<String> flaw = flawOf(filled);
        flaw.ifPresent(this::refuse);
        if (flaw.isPresent()) {
            return;
        }
        List<SplitPart> parts = filled.stream()
                .map(row -> new SplitPart(row.size(), row.colour(), row.pieces().getAsInt()))
                .collect(Collectors.toList());
        StockSplit asked = new StockSplit(requestId, storeId, lot.variant().id(), parts);
        busy.set(true);
        background.execute(() -> send(asked));
    }

    private Optional<String> flawOf(List<SplitRow> filled) {
        if (filled.isEmpty()) {
            return Optional.of(Texts.get("manage.split.none"));
        }
        Set<String> seen = new HashSet<>(Set.of(key(lot.name())));
        for (SplitRow row : filled) {
            Optional<String> flaw = flawOf(row, seen);
            if (flaw.isPresent()) {
                return flaw;
            }
        }
        int total = filled.stream().mapToInt(row -> row.pieces().getAsInt()).sum();
        return total > lot.quantity()
                ? Optional.of(Texts.get("manage.split.too-many", total, lot.quantity())) : Optional.empty();
    }

    private Optional<String> flawOf(SplitRow row, Set<String> seen) {
        if (row.size() == null && row.colour() == null) {
            return Optional.of(Texts.get("manage.split.label-required"));
        }
        if (row.pieces().orElse(0) < 1) {
            return Optional.of(Texts.get("manage.split.quantity-invalid", row.name()));
        }
        if (key(row.name()).equals(key(lot.name()))) {
            return Optional.of(Texts.get("manage.split.same", row.name()));
        }
        return seen.add(key(row.name())) ? Optional.empty()
                : Optional.of(Texts.get("manage.split.twice", row.name()));
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private void count() {
        int total = rows.stream().mapToInt(row -> row.pieces().orElse(0)).sum();
        int rest = lot.quantity() - total;
        tooMany.set(rest < 0);
        String state = rest < 0 ? Texts.get("manage.split.left.over")
                : rest == 0 ? Texts.get("manage.split.left.none") : Texts.get("manage.split.left.some", rest);
        left.set(Texts.get("manage.split.left", total, lot.quantity(), state));
    }

    private void send(StockSplit asked) {
        try {
            api.splitStock(session, asked);
            int total = asked.parts().stream().mapToInt(SplitPart::quantity).sum();
            screen.execute(() -> finished(Texts.get("manage.split.done", total)));
        } catch (ApiException refusal) {
            screen.execute(() -> {
                busy.set(false);
                refuse(refusal.getMessage());
            });
        }
    }

    private void finished(String said) {
        busy.set(false);
        message.set("");
        notice.set("");
        notice.set(said);
        done.run();
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
