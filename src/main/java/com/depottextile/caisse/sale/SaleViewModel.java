package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.Payment;
import com.depottextile.caisse.api.Sale;
import com.depottextile.caisse.api.SaleLine;
import com.depottextile.caisse.api.SaleLineRef;
import com.depottextile.caisse.api.Scan;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Function;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The basket on the screen is always the one the server answered with: prices, totals, stock and
 * change are never computed here. After a refusal the sale is read again, so a lost answer never
 * leaves a basket that differs from the real one.
 */
public class SaleViewModel {

    private static final String OPEN = "OPEN";
    private static final String PAID = "COMPLETED";
    private static final String HELD = "HELD";

    private final ObservableList<SaleLine> lines = FXCollections.observableArrayList();
    private final StringProperty total = new SimpleStringProperty(Money.format(BigDecimal.ZERO));
    private BigDecimal due = BigDecimal.ZERO;
    private final StringProperty scan = new SimpleStringProperty("");
    private final StringProperty cash = new SimpleStringProperty("");
    private final StringProperty card = new SimpleStringProperty("");
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);

    private final DepotApi api;
    private final Session session;
    private final UUID registerId;
    private final Executor background;
    private final Executor screen;
    private Runnable heldSalesChanged = () -> { };
    private UUID saleId;

    public SaleViewModel(DepotApi api, Session session, UUID registerId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.registerId = registerId;
        this.background = background;
        this.screen = screen;
    }

    public ObservableList<SaleLine> getLines() {
        return lines;
    }

    public StringProperty totalProperty() {
        return total;
    }

    public StringProperty scanProperty() {
        return scan;
    }

    public StringProperty cashProperty() {
        return cash;
    }

    public StringProperty cardProperty() {
        return card;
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

    public boolean hasArticles() {
        return !lines.isEmpty();
    }

    public void whenHeldSalesChange(Runnable listener) {
        heldSalesChanged = listener;
    }

    public void scan() {
        String code = scan.get().trim();
        if (code.isEmpty()) {
            return;
        }
        scan.set("");
        scanned(code);
    }

    public void payTheExactAmountInCash() {
        cash.set(due.toPlainString().replace('.', ','));
        card.set("");
    }

    public void scanned(String code) {
        Scan request = new Scan(UUID.randomUUID(), code);
        act(id -> scanOnceMoreIfLost(id, request), true);
    }

    /** The same request id on the second try: the server counts the article once, whichever answer was lost. */
    private Sale scanOnceMoreIfLost(UUID id, Scan request) {
        try {
            return api.scan(session, id, request);
        } catch (ApiException refusal) {
            if (!refusal.isNoAnswer()) {
                throw refusal;
            }
            return api.scan(session, id, request);
        }
    }

    public void add(SaleLine line) {
        act(id -> api.changeQuantity(session, new SaleLineRef(id, line.id()), line.quantity() + 1), false);
    }

    public void takeOff(SaleLine line) {
        if (line.quantity() <= 1) {
            remove(line);
            return;
        }
        act(id -> api.changeQuantity(session, new SaleLineRef(id, line.id()), line.quantity() - 1), false);
    }

    public void remove(SaleLine line) {
        act(id -> api.removeLine(session, new SaleLineRef(id, line.id())), false);
    }

    public void pay() {
        Optional<BigDecimal> cashReceived = amountOf(cash.get());
        Optional<BigDecimal> cardAmount = amountOf(card.get());
        if (cashReceived.isEmpty() || cardAmount.isEmpty()) {
            message.set(Texts.get("money.invalid"));
            return;
        }
        if (saleId == null) {
            message.set(Texts.get("sale.empty"));
            return;
        }
        act(id -> api.pay(session, id, new Payment(cashReceived.get(), cardAmount.get())), false);
    }

    public void abandon() {
        if (saleId != null) {
            act(this::abandoned, false);
        }
    }

    private Sale abandoned(UUID id) {
        api.abandon(session, id);
        return null;
    }

    public void hold(String label) {
        if (!hasArticles()) {
            message.set(Texts.get("sale.empty"));
            return;
        }
        act(id -> api.hold(session, id, label), false);
    }

    public void resume(UUID heldSaleId) {
        if (hasArticles()) {
            message.set(Texts.get("sale.resume.busy"));
            return;
        }
        if (busy.get()) {
            return;
        }
        busy.set(true);
        message.set("");
        notice.set("");
        background.execute(() -> take(heldSaleId));
    }

    private void take(UUID heldSaleId) {
        try {
            adopt(api.resume(session, heldSaleId, registerId), "");
        } catch (ApiException refusal) {
            adoptIfResumedAfterAll(heldSaleId, refusal);
        }
        screen.execute(heldSalesChanged);
    }

    /** A lost answer does not say whether the sale was resumed: unless a reading says so, it is left alone. */
    private void adoptIfResumedAfterAll(UUID heldSaleId, ApiException refusal) {
        Optional<Sale> resumed = refusal.isNoAnswer() ? readIfOpen(heldSaleId) : Optional.empty();
        if (resumed.isPresent()) {
            adopt(resumed.get(), refusal.getMessage());
        } else {
            screen.execute(() -> finish(refusal.getMessage()));
        }
    }

    private Optional<Sale> readIfOpen(UUID id) {
        try {
            Sale current = api.sale(session, id);
            return OPEN.equals(current.status()) ? Optional.of(current) : Optional.empty();
        } catch (ApiException stillLost) {
            return Optional.empty();
        }
    }

    private void adopt(Sale sale, String refusal) {
        saleId = sale.id();
        screen.execute(() -> show(sale, refusal));
    }

    /** One action at a time: a second click or a second scan while one is on its way does nothing. */
    private void act(Function<UUID, Sale> action, boolean startsASale) {
        if (busy.get() || saleId == null && !startsASale) {
            return;
        }
        busy.set(true);
        message.set("");
        notice.set("");
        background.execute(() -> perform(action));
    }

    private void perform(Function<UUID, Sale> action) {
        try {
            if (saleId == null) {
                saleId = api.startSale(session, registerId).id();
            }
            Sale answer = action.apply(saleId);
            screen.execute(() -> show(answer, ""));
        } catch (ApiException refusal) {
            rereadAfter(refusal);
        }
    }

    private void rereadAfter(ApiException refusal) {
        try {
            Sale current = saleId == null ? null : api.sale(session, saleId);
            screen.execute(() -> show(current, refusal.getMessage()));
        } catch (ApiException stillFailing) {
            screen.execute(() -> finish(refusal.getMessage()));
        }
    }

    private void show(Sale sale, String refusal) {
        if (sale == null || !OPEN.equals(sale.status())) {
            close(sale);
        } else {
            lines.setAll(sale.lines());
            total.set(Money.format(sale.total()));
            due = sale.total();
        }
        finish(refusal);
    }

    private void close(Sale sale) {
        if (sale != null && PAID.equals(sale.status())) {
            notice.set(Texts.get("sale.paid", sale.number(), Money.format(sale.changeGiven())));
        }
        if (sale != null && HELD.equals(sale.status())) {
            heldSalesChanged.run();
        }
        saleId = null;
        lines.clear();
        total.set(Money.format(BigDecimal.ZERO));
        due = BigDecimal.ZERO;
        cash.set("");
        card.set("");
    }

    private void finish(String refusal) {
        busy.set(false);
        message.set(refusal);
    }

    private static Optional<BigDecimal> amountOf(String typed) {
        return typed == null || typed.isBlank() ? Optional.of(BigDecimal.ZERO) : Money.parse(typed);
    }
}
