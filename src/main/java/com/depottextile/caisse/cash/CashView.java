package com.depottextile.caisse.cash;

import com.depottextile.caisse.i18n.Texts;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class CashView extends VBox {

    private static final double SPACING = 8;
    private static final double AMOUNT_WIDTH = 120;

    private final CashViewModel model;

    public CashView(CashViewModel model) {
        super(SPACING);
        this.model = model;
        TextField reason = field("cash.reason", model.reasonProperty());
        HBox.setHgrow(reason, Priority.ALWAYS);
        HBox bar = new HBox(SPACING, amount("cash.amount", model.amountProperty()), reason,
                button("cash.put-in", model::putIn), button("cash.take-out", model::takeOut), new Separator(),
                amount("cash.counted", model.countedProperty()), button("cash.close", model::close));
        bar.setAlignment(Pos.CENTER_LEFT);
        Label notice = new Label();
        notice.setStyle("-fx-text-fill: #1b5e20; -fx-font-weight: bold;");
        notice.textProperty().bind(model.noticeProperty());
        Label message = new Label();
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: #b00020;");
        message.textProperty().bind(model.messageProperty());
        getChildren().addAll(new Separator(), bar, notice, message);
        setPadding(new Insets(SPACING, 0, 0, 0));
    }

    private TextField amount(String prompt, StringProperty value) {
        TextField field = field(prompt, value);
        field.setPrefWidth(AMOUNT_WIDTH);
        return field;
    }

    private static TextField field(String prompt, StringProperty value) {
        TextField field = new TextField();
        field.setPromptText(Texts.get(prompt));
        field.textProperty().bindBidirectional(value);
        return field;
    }

    private Button button(String text, Runnable action) {
        Button button = new Button(Texts.get(text));
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.run());
        return button;
    }
}
