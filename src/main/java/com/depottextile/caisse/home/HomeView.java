package com.depottextile.caisse.home;

import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class HomeView extends VBox {

    private static final double SPACING = 12;
    private static final double MARGIN = 32;

    public HomeView(Session session, Runnable onLogOut) {
        super(SPACING);
        Label welcome = new Label(Texts.get("home.welcome", session.user().displayName()));
        welcome.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");
        Label role = new Label(Texts.get("home.role", session.user().role()));
        Button logOut = new Button(Texts.get("home.log-out"));
        logOut.setOnAction(event -> onLogOut.run());
        getChildren().addAll(welcome, role, logOut);
        setPadding(new Insets(MARGIN));
        setAlignment(Pos.CENTER);
    }
}
