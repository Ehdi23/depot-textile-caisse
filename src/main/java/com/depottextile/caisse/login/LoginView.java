package com.depottextile.caisse.login;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.FormView;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;

public class LoginView extends StackPane {

    public LoginView(LoginViewModel model) {
        TextField username = new TextField();
        username.textProperty().bindBidirectional(model.usernameProperty());
        PasswordField pin = new PasswordField();
        pin.getStyleClass().add("pin-field");
        pin.textProperty().bindBidirectional(model.pinProperty());
        pin.setOnAction(event -> model.logIn());
        Button submit = new Button(Texts.get("login.submit"));
        submit.getStyleClass().addAll("primary", "big");
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.disableProperty().bind(model.busyProperty());
        submit.setOnAction(event -> model.logIn());
        Label message = FormView.message("message-bad");
        message.textProperty().bind(model.messageProperty());
        FormView card = new FormView(FormView.title("login.title"), FormView.soft("login.subtitle"),
                FormView.labelled("login.username", username), FormView.labelled("login.pin", pin), submit, message);
        model.messageProperty().addListener((property, before, now) -> {
            if (!now.isEmpty()) {
                AnimatedView.shake(card);
            }
        });
        getChildren().add(card);
    }
}
