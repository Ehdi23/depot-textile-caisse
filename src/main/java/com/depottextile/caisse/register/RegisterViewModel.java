package com.depottextile.caisse.register;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Register;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** Which register this is, and whether it is open: decided by the server, shown here. */
public class RegisterViewModel {

    public enum State { LOADING, CHOOSING, CLOSED, OPEN, UNAVAILABLE }

    private final ObjectProperty<State> state = new SimpleObjectProperty<>(State.LOADING);
    private final ObservableList<Register> registers = FXCollections.observableArrayList();
    private final ObjectProperty<Register> register = new SimpleObjectProperty<>();
    private final ObjectProperty<CashSession> cashSession = new SimpleObjectProperty<>();
    private final StringProperty openingFloat = new SimpleStringProperty("");
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    private final DepotApi api;
    private final Session session;
    private final Executor background;
    private final Executor screen;

    public RegisterViewModel(DepotApi api, Session session, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.background = background;
        this.screen = screen;
    }

    public ObjectProperty<State> stateProperty() {
        return state;
    }

    public ObservableList<Register> getRegisters() {
        return registers;
    }

    public ObjectProperty<Register> registerProperty() {
        return register;
    }

    public ObjectProperty<CashSession> cashSessionProperty() {
        return cashSession;
    }

    public StringProperty openingFloatProperty() {
        return openingFloat;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public StringProperty noticeProperty() {
        return notice;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public void load() {
        state.set(State.LOADING);
        message.set("");
        ask(() -> api.registers(session), this::offer);
    }

    public void choose(Register chosen) {
        register.set(chosen);
        state.set(State.LOADING);
        ask(() -> api.openSessionOf(session, chosen.id()), this::show);
    }

    /** A second click while the opening is on its way does nothing: one opening, one answer. */
    public void openRegister() {
        if (busy.get()) {
            return;
        }
        Optional<BigDecimal> amount = Money.parse(openingFloat.get());
        if (amount.isEmpty()) {
            refuse("money.invalid");
            return;
        }
        busy.set(true);
        message.set("");
        notice.set("");
        background.execute(() -> open(amount.get()));
    }

    public void closed(CashSession report) {
        show(Optional.empty());
        message.set("");
        notice.set(Texts.get("register.closed.report", Money.format(report.expectedCash()),
                Money.format(report.countedCash()), Money.format(report.difference())));
    }

    private void open(BigDecimal amount) {
        try {
            CashSession opened = api.openRegister(session, register.get().id(), amount);
            screen.execute(() -> opened(Optional.of(opened), ""));
        } catch (ApiException refusal) {
            recheckAfter(refusal);
        }
    }

    /** A refused opening may mean the register is already open, by another screen or a lost answer. */
    private void recheckAfter(ApiException refusal) {
        try {
            Optional<CashSession> current = api.openSessionOf(session, register.get().id());
            screen.execute(() -> opened(current, refusal.getMessage()));
        } catch (ApiException stillFailing) {
            screen.execute(() -> opened(Optional.empty(), refusal.getMessage()));
        }
    }

    private void opened(Optional<CashSession> current, String text) {
        busy.set(false);
        show(current);
        message.set(text);
    }

    private void offer(List<Register> all) {
        registers.setAll(all.stream().filter(Register::active).toList());
        if (registers.isEmpty()) {
            unavailable(Texts.get("register.none"));
        } else if (registers.size() == 1) {
            choose(registers.get(0));
        } else {
            state.set(State.CHOOSING);
        }
    }

    private void show(Optional<CashSession> current) {
        cashSession.set(current.orElse(null));
        if (current.isPresent()) {
            openingFloat.set("");
        }
        state.set(current.isPresent() ? State.OPEN : State.CLOSED);
    }

    private void unavailable(String text) {
        state.set(State.UNAVAILABLE);
        message.set(text);
    }

    private <T> void ask(Supplier<T> question, Consumer<T> answer) {
        background.execute(() -> {
            try {
                T result = question.get();
                screen.execute(() -> answer.accept(result));
            } catch (ApiException refusal) {
                screen.execute(() -> unavailable(refusal.getMessage()));
            }
        });
    }

    private void refuse(String key) {
        message.set("");
        message.set(Texts.get(key));
    }
}
