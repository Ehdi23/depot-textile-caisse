package com.depottextile.caisse.sale;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.FormView;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class PaymentView extends VBox {

    private static final double SPACING = 8;
    private static final List<Integer> USUAL_NOTES = List.of(2000, 5000);

    private final SaleViewModel model;
    private final Button hold = new Button(Texts.get("sale.hold.shortcut"));
    private final Button abandon = new Button(Texts.get("sale.abandon.short"));
    private final DoubleProperty shown = new SimpleDoubleProperty(0);
    private Timeline counting = new Timeline();

    public PaymentView(SaleViewModel model) {
        super(SPACING);
        this.model = model;
        getStyleClass().add("card");
        Button pay = new Button(Texts.get("sale.pay.shortcut"));
        pay.getStyleClass().addAll("primary", "big");
        pay.setMaxWidth(Double.MAX_VALUE);
        pay.disableProperty().bind(model.busyProperty());
        pay.setOnAction(event -> model.pay());
        VBox cash = FormView.labelled("sale.cash", amount(model.cashProperty()));
        VBox card = FormView.labelled("sale.card", amount(model.cardProperty()));
        HBox.setHgrow(cash, Priority.ALWAYS);
        HBox.setHgrow(card, Priority.ALWAYS);
        getChildren().addAll(FormView.labelled("sale.total.label", total()), new HBox(SPACING, cash, card),
                usualNotes(), pay, otherEnds());
    }

    public void onHold(Runnable action) {
        hold.setOnAction(event -> action.run());
    }

    public void onAbandon(Runnable action) {
        abandon.setOnAction(event -> action.run());
    }

    private Label total() {
        Label total = new Label();
        total.getStyleClass().add("total");
        total.textProperty().bind(Bindings.createStringBinding(
                () -> Money.format(BigDecimal.valueOf(shown.get()).setScale(2, RoundingMode.HALF_UP)), shown));
        model.dueProperty().addListener((property, before, due) -> {
            counting.stop();
            counting = AnimatedView.glide(shown, due.doubleValue());
        });
        return total;
    }

    private HBox otherEnds() {
        hold.setMaxWidth(Double.MAX_VALUE);
        hold.disableProperty().bind(model.busyProperty());
        HBox.setHgrow(hold, Priority.ALWAYS);
        abandon.getStyleClass().add("danger");
        abandon.setMinWidth(Region.USE_PREF_SIZE);
        abandon.disableProperty().bind(model.busyProperty());
        return new HBox(SPACING, hold, abandon);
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
}
