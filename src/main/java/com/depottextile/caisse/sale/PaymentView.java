package com.depottextile.caisse.sale;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import java.util.List;
import java.util.Locale;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class PaymentView extends VBox {

    private static final double SPACING = 8;
    private static final List<Integer> USUAL_NOTES = List.of(2000, 5000);

    private final SaleViewModel model;

    public PaymentView(SaleViewModel model) {
        super(SPACING);
        this.model = model;
        getStyleClass().add("card");
        Label total = new Label();
        total.getStyleClass().add("total");
        total.textProperty().bind(model.totalProperty());
        Button pay = button("sale.pay", model::pay);
        pay.getStyleClass().addAll("primary", "big");
        Button abandon = button("sale.abandon", model::abandon);
        abandon.getStyleClass().add("danger");
        Label notice = FormView.message("message-ok");
        notice.textProperty().bind(model.noticeProperty());
        Label message = FormView.message("message-bad");
        message.textProperty().bind(model.messageProperty());
        VBox cash = FormView.labelled("sale.cash", amount(model.cashProperty()));
        VBox card = FormView.labelled("sale.card", amount(model.cardProperty()));
        HBox.setHgrow(cash, Priority.ALWAYS);
        HBox.setHgrow(card, Priority.ALWAYS);
        getChildren().addAll(FormView.labelled("sale.total.label", total), new HBox(SPACING, cash, card),
                usualNotes(), pay, abandon, notice, message);
    }

    private TextField amount(StringProperty value) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(value);
        field.setOnAction(event -> model.pay());
        return field;
    }

    private HBox usualNotes() {
        HBox row = new HBox(SPACING / 2, quick(Texts.get("sale.cash.exact"), model::payTheExactAmountInCash));
        USUAL_NOTES.forEach(note -> row.getChildren().add(
                quick(String.format(Locale.FRENCH, "%,d", note), () -> model.cashProperty().set(note.toString()))));
        return row;
    }

    private static Button quick(String text, Runnable action) {
        Button quick = new Button(text);
        quick.getStyleClass().add("quick");
        quick.setFocusTraversable(false);
        quick.setMaxWidth(Double.MAX_VALUE);
        quick.setOnAction(event -> action.run());
        HBox.setHgrow(quick, Priority.ALWAYS);
        return quick;
    }

    private Button button(String text, Runnable action) {
        Button button = new Button(Texts.get(text));
        button.setMaxWidth(Double.MAX_VALUE);
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.run());
        return button;
    }
}
