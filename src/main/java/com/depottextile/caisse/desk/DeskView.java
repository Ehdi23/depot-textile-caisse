package com.depottextile.caisse.desk;

import com.depottextile.caisse.cash.CashView;
import com.depottextile.caisse.cash.CashViewModel;
import com.depottextile.caisse.held.HeldSalesView;
import com.depottextile.caisse.held.HeldSalesViewModel;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.sale.PaymentView;
import com.depottextile.caisse.sale.SaleView;
import com.depottextile.caisse.sale.SaleViewModel;
import com.depottextile.caisse.scanner.PhoneLinkView;
import com.depottextile.caisse.ui.CheckView;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import java.util.function.Supplier;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class DeskView extends BorderPane {

    private static final double SIDE_WIDTH = 300;
    private static final double GAP = 14;

    private final SaleViewModel sale;
    private final CashViewModel cash;
    private final OverlayView overlay;
    private final SaleView basket;
    private final HBox bar = new HBox();
    private final Region gap = new Region();
    private final EventHandler<KeyEvent> shortcuts = this::shortcut;

    public DeskView(SaleViewModel sale, HeldSalesViewModel held, CashViewModel cash, ShellView shell) {
        this.sale = sale;
        this.cash = cash;
        this.overlay = shell.overlay();
        this.basket = new SaleView(sale);
        setCenter(workArea(held));
        setBottom(bottomBar());
        shell.toasts().refusalsOf(sale.messageProperty());
        shell.toasts().refusalsOf(held.messageProperty());
        shell.toasts().refusalsOf(cash.messageProperty());
        shell.toasts().noticesOf(cash.noticeProperty());
        sale.noticeProperty().addListener((property, before, paid) -> validated(paid));
        cash.noticeProperty().addListener((property, before, recorded) -> closeAfter(recorded));
        overlay.whenClosed(basket::focusScan);
        sceneProperty().addListener((property, before, now) -> listenTo(before, now));
    }

    public void offerPhone(Supplier<String> link) {
        bar.getChildren().add(bar.getChildren().indexOf(gap), button("scanner.link.open", () -> overlay.open(
                new DialogView("scanner.link.title", new PhoneLinkView(link.get()))
                        .confirm("dialog.done", overlay::close))));
    }

    private HBox workArea(HeldSalesViewModel held) {
        PaymentView payment = new PaymentView(sale);
        payment.onHold(this::hold);
        payment.onAbandon(this::abandon);
        HeldSalesView waiting = new HeldSalesView(held, sale);
        VBox.setVgrow(waiting, Priority.ALWAYS);
        VBox side = new VBox(GAP, payment, waiting);
        side.setPrefWidth(SIDE_WIDTH);
        side.setMinWidth(SIDE_WIDTH);
        HBox.setHgrow(basket, Priority.ALWAYS);
        HBox work = new HBox(GAP, basket, side);
        work.getStyleClass().add("work");
        return work;
    }

    private HBox bottomBar() {
        HBox.setHgrow(gap, Priority.ALWAYS);
        Button close = button("cash.close", () -> overlay.open(CashView.closing(cash, overlay::close)));
        close.getStyleClass().add("danger");
        bar.getStyleClass().add("bottom-bar");
        bar.getChildren().addAll(
                button("cash.put-in", () -> overlay.open(CashView.putIn(cash, overlay::close))),
                button("cash.take-out", () -> overlay.open(CashView.takeOut(cash, overlay::close))), gap, close);
        return bar;
    }

    private static Button button(String key, Runnable action) {
        Button button = new Button(Texts.get(key));
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setFocusTraversable(false);
        button.setOnAction(event -> action.run());
        return button;
    }

    private void hold() {
        if (!sale.hasArticles()) {
            sale.hold(null);
            return;
        }
        TextField name = new TextField();
        overlay.open(new DialogView("held.hold.title", FormView.labelled("held.label", name))
                .cancel("dialog.cancel", overlay::close)
                .confirm("held.hold", () -> {
                    overlay.close();
                    sale.hold(name.getText());
                }));
        name.requestFocus();
    }

    private void abandon() {
        if (sale.hasArticles()) {
            overlay.open(new DialogView("sale.abandon.title", FormView.soft("sale.abandon.hint"))
                    .cancel("sale.abandon.keep", overlay::close)
                    .confirm("sale.abandon", () -> {
                        overlay.close();
                        sale.abandon();
                    }));
        }
    }

    private void validated(String paid) {
        if (!paid.isEmpty()) {
            Label change = FormView.text(paid);
            change.getStyleClass().add("paid");
            DialogView done = new DialogView("sale.validated", new CheckView(), change)
                    .confirm("sale.next", overlay::close);
            done.setAlignment(Pos.CENTER);
            overlay.open(done);
        }
    }

    private void closeAfter(String recorded) {
        if (!recorded.isEmpty()) {
            overlay.close();
        }
    }

    private void listenTo(Scene before, Scene now) {
        if (before != null) {
            before.removeEventFilter(KeyEvent.KEY_PRESSED, shortcuts);
        }
        if (now != null) {
            now.addEventFilter(KeyEvent.KEY_PRESSED, shortcuts);
        }
    }

    private void shortcut(KeyEvent key) {
        if (overlay.isOpen()) {
            return;
        }
        if (key.getCode() == KeyCode.F2) {
            basket.focusScan();
        } else if (key.getCode() == KeyCode.F4) {
            hold();
        } else if (key.getCode() == KeyCode.F8) {
            sale.pay();
        }
    }
}
