package com.depottextile.caisse.held;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.DepotApi;
import com.depottextile.caisse.api.HeldSale;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Executor;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class HeldSalesViewModel {

    private static final DateTimeFormatter HOUR =
            DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Africa/Algiers"));

    private final ObservableList<HeldSale> sales = FXCollections.observableArrayList();
    private final StringProperty title = new SimpleStringProperty(Texts.get("held.title", 0));
    private final StringProperty label = new SimpleStringProperty("");
    private final StringProperty message = new SimpleStringProperty("");

    private final DepotApi api;
    private final Session session;
    private final CashSession till;
    private final Executor background;
    private final Executor screen;

    public HeldSalesViewModel(DepotApi api, Session session, CashSession till, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.till = till;
        this.background = background;
        this.screen = screen;
    }

    public ObservableList<HeldSale> getSales() {
        return sales;
    }

    public StringProperty titleProperty() {
        return title;
    }

    public StringProperty labelProperty() {
        return label;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public void refresh() {
        label.set("");
        background.execute(this::read);
    }

    private void read() {
        try {
            List<HeldSale> found = api.heldSales(session, till);
            screen.execute(() -> show(found));
        } catch (ApiException refusal) {
            screen.execute(() -> message.set(refusal.getMessage()));
        }
    }

    private void show(List<HeldSale> found) {
        sales.setAll(found);
        title.set(Texts.get("held.title", found.size()));
        message.set("");
    }

    public static String describe(HeldSale sale) {
        String name = sale.holdLabel() == null ? Texts.get("held.unnamed") : sale.holdLabel();
        return Texts.get("held.line", name, Money.format(sale.total()), HOUR.format(sale.createdAt()));
    }
}
