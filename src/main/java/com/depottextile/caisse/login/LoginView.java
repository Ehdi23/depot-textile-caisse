package com.depottextile.caisse.login;

import com.depottextile.caisse.i18n.Texts;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

public class LoginView extends VBox {

    private static final double SPACING = 12;
    private static final double MARGIN = 32;
    private static final double WIDTH = 360;

    public LoginView(LoginViewModel model) {
        super(SPACING);
        Label title = new Label(Texts.get("login.title"));
        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        TextField username = new TextField();
        username.setPromptText(Texts.get("login.username"));
        username.textProperty().bindBidirectional(model.usernameProperty());
        PasswordField pin = new PasswordField();
        pin.setPromptText(Texts.get("login.pin"));
        pin.textProperty().bindBidirectional(model.pinProperty());
        pin.setOnAction(event -> model.logIn());
        Button submit = new Button(Texts.get("login.submit"));
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.disableProperty().bind(model.busyProperty());
        submit.setOnAction(event -> model.logIn());
        Label message = new Label();
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: #b00020;");
        message.textProperty().bind(model.messageProperty());
        getChildren().addAll(title, username, pin, submit, message);
        setPadding(new Insets(MARGIN));
        setAlignment(Pos.CENTER);
        setMaxWidth(WIDTH);
    }
}
