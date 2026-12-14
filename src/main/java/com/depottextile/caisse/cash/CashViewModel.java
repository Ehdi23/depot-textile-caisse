package com.depottextile.caisse.cash;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CashMove;
import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class CashViewModel {

    private final StringProperty amount = new SimpleStringProperty("");
    private final StringProperty reason = new SimpleStringProperty("");
    private final StringProperty counted = new SimpleStringProperty("");
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    private final DepotApi api;
    private final Session session;
    private final UUID cashSessionId;
    private final Executor background;
    private final Executor screen;
    private BooleanSupplier saleInProgress = () -> false;
    private Consumer<CashSession> onClosed = report -> { };
    private CashMove notYetRecorded;

    public CashViewModel(DepotApi api, Session session, UUID cashSessionId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.cashSessionId = cashSessionId;
        this.background = background;
        this.screen = screen;
    }

    public StringProperty amountProperty() {
        return amount;
    }

    public StringProperty reasonProperty() {
        return reason;
    }

    public StringProperty countedProperty() {
        return counted;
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

    public void whileASaleIsInProgress(BooleanSupplier check) {
        saleInProgress = check;
    }

    public void whenClosed(Consumer<CashSession> listener) {
        onClosed = listener;
    }

    public void putIn() {
        move(false);
    }

    public void takeOut() {
        move(true);
    }

    public void close() {
        if (busy.get()) {
            return;
        }
        Optional<BigDecimal> typed = Money.parse(counted.get());
        if (saleInProgress.getAsBoolean()) {
            refuse("cash.close.sale-in-progress");
        } else if (typed.isEmpty()) {
            refuse("money.invalid");
        } else {
            start(() -> closeWith(typed.get()));
        }
    }

    private void move(boolean takenOut) {
        if (busy.get()) {
            return;
        }
        Optional<BigDecimal> typed = Money.parse(amount.get()).filter(value -> value.signum() > 0);
        String why = reason.get().trim();
        if (typed.isEmpty()) {
            refuse("money.invalid");
        } else if (why.isEmpty()) {
            refuse("cash.reason.missing");
        } else {
            CashMove move = sameIntention(new CashMove(UUID.randomUUID(), takenOut, typed.get(), why));
            start(() -> send(move));
        }
    }

    /**
     * A movement that got no answer may have been recorded. Tried again as it is, it keeps its
     * request id, so the server counts it once; changed, it is another movement.
     */
    private CashMove sameIntention(CashMove typed) {
        CashMove last = notYetRecorded;
        boolean unchanged = last != null && last.takenOut() == typed.takenOut()
                && last.amount().compareTo(typed.amount()) == 0 && last.reason().equals(typed.reason());
        notYetRecorded = unchanged ? notYetRecorded : typed;
        return notYetRecorded;
    }

    private void send(CashMove move) {
        try {
            sendOnceMoreIfLost(move);
            screen.execute(() -> recorded(move));
        } catch (ApiException refusal) {
            screen.execute(() -> finish(refusal.getMessage()));
        }
    }

    private void sendOnceMoreIfLost(CashMove move) {
        try {
            api.moveCash(session, cashSessionId, move);
        } catch (ApiException refusal) {
            if (!refusal.isNoAnswer()) {
                throw refusal;
            }
            api.moveCash(session, cashSessionId, move);
        }
    }

    private void recorded(CashMove move) {
        notYetRecorded = null;
        amount.set("");
        reason.set("");
        notice.set(Texts.get(move.takenOut() ? "cash.take-out.done" : "cash.put-in.done",
                Money.format(move.amount())));
        busy.set(false);
    }

    private void closeWith(BigDecimal countedCash) {
        try {
            CashSession report = api.closeRegister(session, cashSessionId, countedCash);
            screen.execute(() -> closed(report));
        } catch (ApiException refusal) {
            recheckAfter(refusal);
        }
    }

    /** A refused closing may be one that succeeded while its answer was lost. */
    private void recheckAfter(ApiException refusal) {
        try {
            CashSession now = api.cashSession(session, cashSessionId);
            screen.execute(() -> {
                if (now.isClosed()) {
                    closed(now);
                } else {
                    finish(refusal.getMessage());
                }
            });
        } catch (ApiException stillFailing) {
            screen.execute(() -> finish(refusal.getMessage()));
        }
    }

    private void closed(CashSession report) {
        counted.set("");
        busy.set(false);
        onClosed.accept(report);
    }

    private void start(Runnable work) {
        busy.set(true);
        message.set("");
        notice.set("");
        background.execute(work);
    }

    private void finish(String refusal) {
        busy.set(false);
        message.set(refusal);
    }

    private void refuse(String key) {
        message.set("");
        message.set(Texts.get(key));
    }
}
