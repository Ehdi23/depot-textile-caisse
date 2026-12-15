package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import java.util.List;
import java.util.concurrent.Executor;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class NamesViewModel {

    private final ObservableList<Named> names = FXCollections.observableArrayList();
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final CatalogApi api;
    private final Session session;
    private final NameKind kind;
    private final Executor background;
    private final Executor screen;

    public NamesViewModel(CatalogApi api, Session session, NameKind kind, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.kind = kind;
        this.background = background;
        this.screen = screen;
    }

    public ObservableList<Named> getNames() {
        return names;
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

    public void load() {
        work(() -> { }, "");
    }

    public void add(String name) {
        String typed = typed(name);
        if (named(typed)) {
            work(() -> api.addName(session, kind, typed), Texts.get("manage.names.saved", typed));
        }
    }

    public void rename(Named known, String name) {
        String typed = typed(name);
        if (named(typed)) {
            work(() -> api.rename(session, kind, new Named(known.id(), typed)),
                    Texts.get("manage.names.saved", typed));
        }
    }

    public void remove(Named known) {
        work(() -> api.removeName(session, kind, known.id()), Texts.get("manage.names.removed", known.name()));
    }

    private static String typed(String name) {
        return name == null ? "" : name.trim();
    }

    private boolean named(String typed) {
        if (typed.isEmpty()) {
            refuse(Texts.get("manage.names.name-required"));
        }
        return !typed.isEmpty();
    }

    private void work(Runnable change, String done) {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        background.execute(() -> {
            try {
                change.run();
                List<Named> found = api.names(session, kind);
                screen.execute(() -> show(found, done));
            } catch (ApiException refusal) {
                screen.execute(() -> refused(refusal.getMessage()));
            }
        });
    }

    private void refused(String reason) {
        busy.set(false);
        refuse(reason);
    }

    private void show(List<Named> found, String done) {
        busy.set(false);
        names.setAll(found);
        message.set("");
        notice.set("");
        notice.set(done);
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
