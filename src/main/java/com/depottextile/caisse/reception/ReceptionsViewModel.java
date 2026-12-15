package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.NewReception;
import com.depottextile.caisse.api.Reception;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.ReceptionSummary;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class ReceptionsViewModel {

    private static final ZoneId SHOP = ZoneId.of("Africa/Algiers");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM").withZone(SHOP);
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm").withZone(SHOP);

    private final ObservableList<ReceptionSummary> receptions = FXCollections.observableArrayList();
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final ReceptionApi api;
    private final Session session;
    private final UUID storeId;
    private final Executor background;
    private final Executor screen;
    private UUID requestId = UUID.randomUUID();
    private Consumer<UUID> opened = receptionId -> { };

    public ReceptionsViewModel(ReceptionApi api, Session session, UUID storeId, Executor background,
            Executor screen) {
        this.api = api;
        this.session = session;
        this.storeId = storeId;
        this.background = background;
        this.screen = screen;
    }

    public void whenOpened(Consumer<UUID> action) {
        opened = action;
    }

    public ObservableList<ReceptionSummary> getReceptions() {
        return receptions;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public void load() {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        background.execute(() -> {
            try {
                List<ReceptionSummary> found = api.drafts(session, storeId);
                screen.execute(() -> show(found));
            } catch (ApiException refusal) {
                screen.execute(() -> refused(refusal.getMessage()));
            }
        });
    }

    public void open(UUID receptionId) {
        opened.accept(receptionId);
    }

    public void create(String label) {
        String name = label == null ? "" : label.trim();
        if (name.isEmpty()) {
            refuse(Texts.get("reception.name-required"));
            return;
        }
        if (busy.get()) {
            return;
        }
        busy.set(true);
        NewReception asked = new NewReception(requestId, storeId, name);
        background.execute(() -> {
            try {
                Reception made = api.create(session, asked);
                screen.execute(() -> created(made));
            } catch (ApiException refusal) {
                screen.execute(() -> refused(refusal.getMessage()));
            }
        });
    }

    public static String describe(ReceptionSummary reception) {
        String day = DAY.format(reception.createdAt());
        String hour = HOUR.format(reception.createdAt());
        return reception.lineCount() == 0 ? Texts.get("reception.summary.empty", day, hour)
                : Texts.get("reception.summary", day, hour, reception.lineCount(), reception.announcedQuantity());
    }

    private void show(List<ReceptionSummary> found) {
        busy.set(false);
        message.set("");
        receptions.setAll(found);
    }

    private void created(Reception made) {
        busy.set(false);
        message.set("");
        requestId = UUID.randomUUID();
        opened.accept(made.id());
    }

    private void refused(String reason) {
        busy.set(false);
        refuse(reason);
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
