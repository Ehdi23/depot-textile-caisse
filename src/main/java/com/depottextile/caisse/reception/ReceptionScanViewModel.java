package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CartonScan;
import com.depottextile.caisse.api.Cartons;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.LineRef;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.OnceMore;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.WholeNumber;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class ReceptionScanViewModel {

    private final ObservableList<ReceptionLine> lines = FXCollections.observableArrayList();
    private final ObservableList<String> brands = FXCollections.observableArrayList();
    private final ObservableList<String> categories = FXCollections.observableArrayList();
    private final StringProperty title = new SimpleStringProperty("");
    private final StringProperty brand = new SimpleStringProperty("");
    private final StringProperty category = new SimpleStringProperty("");
    private final StringProperty piecesPerCarton = new SimpleStringProperty("12");
    private final StringProperty code = new SimpleStringProperty("");
    private final StringProperty summary = new SimpleStringProperty("");
    private final BooleanProperty invoiced = new SimpleBooleanProperty(false);
    private final ObjectProperty<UUID> flashed = new SimpleObjectProperty<>();
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final Map<String, Named> known = new ConcurrentHashMap<>();
    private final Deque<Waiting> waiting = new ArrayDeque<>();
    private final ReceptionApi api;
    private final CatalogApi catalog;
    private final Session session;
    private final Executor background;
    private final Executor screen;
    private UUID receptionId;

    public ReceptionScanViewModel(ReceptionApi api, CatalogApi catalog, Session session, Executor background,
            Executor screen) {
        this.api = api;
        this.catalog = catalog;
        this.session = session;
        this.background = background;
        this.screen = screen;
    }

    private record Waiting(UUID requestId, String code, String brand, String category, int pieces) {
    }

    public ObservableList<ReceptionLine> getLines() {
        return lines;
    }

    public ObservableList<String> getBrands() {
        return brands;
    }

    public ObservableList<String> getCategories() {
        return categories;
    }

    public StringProperty titleProperty() {
        return title;
    }

    public StringProperty brandProperty() {
        return brand;
    }

    public StringProperty categoryProperty() {
        return category;
    }

    public StringProperty piecesPerCartonProperty() {
        return piecesPerCarton;
    }

    public StringProperty codeProperty() {
        return code;
    }

    public StringProperty summaryProperty() {
        return summary;
    }

    public BooleanProperty invoicedProperty() {
        return invoiced;
    }

    public ObjectProperty<UUID> flashedProperty() {
        return flashed;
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
        background.execute(this::read);
    }

    private void read() {
        try {
            Reception found = api.reception(session, receptionId);
            List<Named> foundBrands = catalog.names(session, NameKind.BRAND);
            List<Named> foundCategories = catalog.names(session, NameKind.CATEGORY);
            foundBrands.forEach(named -> known.put(key(NameKind.BRAND, named.name()), named));
            foundCategories.forEach(named -> known.put(key(NameKind.CATEGORY, named.name()), named));
            screen.execute(() -> {
                brands.setAll(foundBrands.stream().map(Named::name).collect(Collectors.toList()));
                categories.setAll(foundCategories.stream().map(Named::name).collect(Collectors.toList()));
                show(found);
            });
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    public void scan() {
        String typed = code.get().trim();
        if (typed.isEmpty()) {
            return;
        }
        int pieces = WholeNumber.parse(piecesPerCarton.get()).orElse(0);
        if (brand.get().isBlank()) {
            refuse(Texts.get("reception.brand-required"));
        } else if (pieces < 1) {
            refuse(Texts.get("reception.pieces-required"));
        } else {
            code.set("");
            waiting.add(new Waiting(UUID.randomUUID(), typed, brand.get().trim(), category.get().trim(), pieces));
            next();
        }
    }

    public void changeCartons(ReceptionLine line, int delta) {
        int wanted = line.cartons().count() + delta;
        int least = line.expectedQuantity() == null ? 1 : 0;
        if (wanted >= least) {
            Cartons cartons = new Cartons(wanted, line.cartons().piecesPerCarton());
            change(() -> api.setCartons(session, new LineRef(receptionId, line.id()), cartons));
        }
    }

    public void changePieces(ReceptionLine line, String typed) {
        int pieces = WholeNumber.parse(typed).orElse(0);
        if (pieces < 1) {
            refuse(Texts.get("reception.pieces-required"));
        } else if (pieces != line.cartons().piecesPerCarton()) {
            Cartons cartons = new Cartons(line.cartons().count(), pieces);
            change(() -> api.setCartons(session, new LineRef(receptionId, line.id()), cartons));
        }
    }

    public void remove(ReceptionLine line) {
        change(() -> api.removeLine(session, new LineRef(receptionId, line.id())));
    }

    private void next() {
        if (busy.get() || waiting.isEmpty()) {
            return;
        }
        busy.set(true);
        Waiting carton = waiting.poll();
        background.execute(() -> send(carton));
    }

    private void send(Waiting carton) {
        try {
            UUID brandId = idOf(NameKind.BRAND, carton.brand());
            UUID categoryId = carton.category().isEmpty() ? null : idOf(NameKind.CATEGORY, carton.category());
            CartonScan asked = new CartonScan(carton.requestId(), carton.code(), brandId, categoryId,
                    carton.pieces());
            Reception now = OnceMore.ifLost(() -> api.scan(session, receptionId, asked));
            screen.execute(() -> done(now));
        } catch (ApiException refusal) {
            screen.execute(() -> refused(refusal.getMessage()));
        }
    }

    private UUID idOf(NameKind kind, String name) {
        Named found = known.get(key(kind, name));
        if (found == null) {
            Named created = catalog.addName(session, kind, name);
            known.put(key(kind, name), created);
            screen.execute(() -> noted(kind, created));
            return created.id();
        }
        return found.id();
    }

    private void noted(NameKind kind, Named created) {
        (kind == NameKind.BRAND ? brands : categories).add(created.name());
        notice.set("");
        notice.set(Texts.get("reception.name-created", created.name()));
    }

    private static String key(NameKind kind, String name) {
        return kind + ":" + name.toLowerCase(Locale.ROOT);
    }

    private void change(Supplier<Reception> call) {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        background.execute(() -> {
            try {
                Reception now = call.get();
                screen.execute(() -> done(now));
            } catch (ApiException refusal) {
                screen.execute(() -> refused(refusal.getMessage()));
            }
        });
    }

    private void done(Reception now) {
        busy.set(false);
        message.set("");
        show(now);
        next();
    }

    private void refused(String reason) {
        busy.set(false);
        waiting.clear();
        refuse(reason);
    }

    private void show(Reception found) {
        title.set(found.label());
        invoiced.set(found.invoiced());
        Map<UUID, Integer> before = lines.stream()
                .collect(Collectors.toMap(ReceptionLine::id, line -> line.cartons().count()));
        lines.setAll(found.lines());
        found.lines().stream()
                .filter(line -> !Objects.equals(before.get(line.id()), line.cartons().count()))
                .findFirst().ifPresent(line -> flashed.set(line.id()));
        int cartons = found.lines().stream().mapToInt(line -> line.cartons().count()).sum();
        int pieces = found.lines().stream().mapToInt(line -> line.cartons().pieces()).sum();
        int expected = found.lines().stream().filter(line -> line.expectedQuantity() != null)
                .mapToInt(ReceptionLine::expectedQuantity).sum();
        summary.set(found.invoiced() ? Texts.get("reception.summary.invoiced", cartons, pieces, expected)
                : Texts.get("reception.summary.scanned", cartons, pieces));
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
