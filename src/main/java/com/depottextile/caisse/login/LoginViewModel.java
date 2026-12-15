package com.depottextile.caisse.login;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** What the login screen decides, without any window: it is tested without starting JavaFX. */
public class LoginViewModel {

    private final StringProperty username = new SimpleStringProperty("");
    private final StringProperty pin = new SimpleStringProperty("");
    private final StringProperty message = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    private final DepotApi api;
    private final Executor background;
    private final Executor screen;
    private final Consumer<Session> onLoggedIn;

    public LoginViewModel(DepotApi api, Executor background, Executor screen, Consumer<Session> onLoggedIn) {
        this.api = api;
        this.background = background;
        this.screen = screen;
        this.onLoggedIn = onLoggedIn;
    }

    public StringProperty usernameProperty() {
        return username;
    }

    public StringProperty pinProperty() {
        return pin;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    /** A second click while the first attempt is on its way does nothing: one attempt, one answer. */
    public void logIn() {
        if (busy.get()) {
            return;
        }
        String name = username.get().trim();
        String secret = pin.get();
        pin.set("");
        if (name.isEmpty() || secret.isBlank()) {
            refuse("login.missing");
            return;
        }
        busy.set(true);
        message.set("");
        background.execute(() -> attempt(name, secret));
    }

    private void attempt(String name, String secret) {
        try {
            Session session = api.logInWithPin(name, secret);
            screen.execute(() -> finish("", session));
        } catch (ApiException refusal) {
            screen.execute(() -> finish(refusal.getMessage(), null));
        }
    }

    private void finish(String text, Session session) {
        busy.set(false);
        message.set(text);
        if (session != null) {
            onLoggedIn.accept(session);
        }
    }

    private void refuse(String key) {
        message.set("");
        message.set(Texts.get(key));
    }
}
