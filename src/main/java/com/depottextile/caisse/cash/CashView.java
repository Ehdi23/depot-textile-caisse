package com.depottextile.caisse.cash;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import javafx.beans.property.StringProperty;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class CashView extends VBox {

    private static final double AMOUNT_WIDTH = 150;

    private final CashViewModel model;

    public CashView(CashViewModel model, Node... others) {
        this.model = model;
        TextField reason = field("cash.reason", model.reasonProperty());
        HBox.setHgrow(reason, Priority.ALWAYS);
        reason.setMinWidth(AMOUNT_WIDTH / 2);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.SOMETIMES);
        Button close = button("cash.close", model::close);
        close.getStyleClass().add("danger");
        HBox bar = new HBox(amount("cash.amount", model.amountProperty()), reason,
                button("cash.put-in", model::putIn), button("cash.take-out", model::takeOut), gap,
                amount("cash.counted", model.countedProperty()), close);
        bar.getChildren().addAll(others);
        bar.getStyleClass().add("bottom-bar");
        Label notice = FormView.message("message-ok");
        notice.textProperty().bind(model.noticeProperty());
        Label message = FormView.message("message-bad");
        message.textProperty().bind(model.messageProperty());
        VBox messages = new VBox(notice, message);
        messages.getStyleClass().add("messages");
        getChildren().addAll(messages, bar);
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
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.run());
        return button;
    }
}
