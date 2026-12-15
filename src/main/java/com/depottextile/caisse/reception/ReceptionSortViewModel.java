package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class ReceptionSortViewModel {

    public static final Named EVERYTHING = new Named(null, Texts.get("sort.filter.all"));
    public static final Named TO_SORT = new Named(null, Texts.get("sort.filter.todo"));
    public static final Named GAPS = new Named(null, Texts.get("sort.filter.gaps"));

    private final ObservableList<ReceptionLine> lines = FXCollections.observableArrayList();
    private final ObservableList<ReceptionLine> shown = FXCollections.observableArrayList();
    private final ObservableList<Named> filters = FXCollections.observableArrayList(EVERYTHING, TO_SORT, GAPS);
    private final ObjectProperty<Named> filter = new SimpleObjectProperty<>(EVERYTHING);
    private final StringProperty title = new SimpleStringProperty("");
    private final StringProperty announced = new SimpleStringProperty("0");
    private final StringProperty counted = new SimpleStringProperty("0");
    private final StringProperty gap = new SimpleStringProperty("0");
    private final StringProperty left = new SimpleStringProperty("0");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final ReceptionApi api;
    private final Session session;
    private final Executor background;
    private final Executor screen;
    private UUID receptionId;
    private Runnable validated = () -> { };

    public ReceptionSortViewModel(ReceptionApi api, Session session, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.background = background;
        this.screen = screen;
        filter.addListener((property, before, now) -> sift());
    }

    public void whenValidated(Runnable action) {
        validated = action;
    }

    public UUID receptionId() {
        return receptionId;
    }

    public ObservableList<ReceptionLine> getShown() {
        return shown;
    }

    public ObservableList<Named> getFilters() {
        return filters;
    }

    public ObjectProperty<Named> filterProperty() {
        return filter;
    }

    public StringProperty titleProperty() {
        return title;
    }

    public StringProperty announcedProperty() {
        return announced;
    }

    public StringProperty countedProperty() {
        return counted;
    }

    public StringProperty gapProperty() {
        return gap;
    }

    public StringProperty leftProperty() {
        return left;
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
        filter.set(EVERYTHING);
        background.execute(() -> {
            try {
                Reception found = api.reception(session, id);
                screen.execute(() -> show(found));
            } catch (ApiException refusal) {
                screen.execute(() -> refuse(refusal.getMessage()));
            }
        });
    }

    public void show(Reception reception) {
        title.set(reception.label());
        lines.setAll(reception.lines());
        List<Named> brands = reception.lines().stream().map(ReceptionLine::brand).distinct()
                .collect(Collectors.toList());
        filters.setAll(EVERYTHING, TO_SORT, GAPS);
        filters.addAll(brands);
        int said = lines.stream().mapToInt(line -> line.quantities().announced()).sum();
        int real = lines.stream().mapToInt(line -> line.quantities().real()).sum();
        announced.set(String.valueOf(said));
        counted.set(String.valueOf(real));
        gap.set(ReceptionLines.signed(real - said));
        left.set(String.valueOf(real - lines.stream().mapToInt(line -> line.quantities().sorted()).sum()));
        sift();
    }

    public void validate() {
        long unsorted = lines.stream().filter(line -> !line.isSorted()).count();
        if (lines.isEmpty()) {
            refuse(Texts.get("sort.nothing"));
        } else if (unsorted > 0) {
            filter.set(TO_SORT);
            refuse(Texts.get("sort.unsorted", unsorted));
        } else if (!busy.get()) {
            busy.set(true);
            background.execute(this::send);
        }
    }

    private void send() {
        try {
            Reception done = api.validate(session, receptionId);
            int pieces = done.lines().stream().mapToInt(line -> line.quantities().sorted()).sum();
            screen.execute(() -> {
                busy.set(false);
                message.set("");
                notice.set("");
                notice.set(Texts.get("sort.validated", pieces));
                validated.run();
            });
        } catch (ApiException refusal) {
            screen.execute(() -> {
                busy.set(false);
                refuse(refusal.getMessage());
            });
        }
    }

    private void sift() {
        Named chosen = filter.get();
        Predicate<ReceptionLine> kept = line -> true;
        if (chosen == TO_SORT) {
            kept = line -> !line.isSorted();
        } else if (chosen == GAPS) {
            kept = line -> line.quantities().gap() != 0;
        } else if (chosen != EVERYTHING) {
            kept = line -> line.brand().equals(chosen);
        }
        shown.setAll(lines.stream().filter(kept).collect(Collectors.toList()));
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
