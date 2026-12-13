package com.depottextile.caisse.register;

import com.depottextile.caisse.api.CashSession;
import com.depottextile.caisse.api.Register;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.register.RegisterViewModel.State;
import java.util.function.Function;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class RegisterView extends BorderPane {

    private static final double SPACING = 12;
    private static final double MARGIN = 24;
    private static final double FORM_WIDTH = 360;
    private static final String TITLE = "-fx-font-size: 22px; -fx-font-weight: bold;";

    private final Button logOut = new Button(Texts.get("register.log-out"));
    private final RegisterViewModel model;
    private final Function<CashSession, Node> openScreen;

    public RegisterView(RegisterViewModel model, Session session, Function<CashSession, Node> openScreen) {
        this.model = model;
        this.openScreen = openScreen;
        setPadding(new Insets(MARGIN));
        setTop(header(session));
        Label message = new Label();
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: #b00020;");
        message.textProperty().bind(model.messageProperty());
        Label notice = new Label();
        notice.setWrapText(true);
        notice.setStyle("-fx-text-fill: #1b5e20; -fx-font-weight: bold;");
        notice.textProperty().bind(model.noticeProperty());
        setBottom(new VBox(notice, message));
        model.stateProperty().addListener((property, before, now) -> setCenter(bodyFor(now)));
        setCenter(bodyFor(model.stateProperty().get()));
    }

    public void onLogOut(Runnable action) {
        logOut.setOnAction(event -> action.run());
    }

    private Node header(Session session) {
        Label register = new Label();
        register.textProperty().bind(Bindings.createStringBinding(
                () -> describe(model.registerProperty().get()), model.registerProperty()));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        Label cashier = new Label(Texts.get("register.cashier", session.user().displayName()));
        HBox header = new HBox(SPACING, cashier, register, gap, logOut);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private Node bodyFor(State state) {
        return switch (state) {
            case LOADING -> centred(new Label(Texts.get("register.loading")));
            case CHOOSING -> choice();
            case CLOSED -> opening();
            case OPEN -> openScreen.apply(model.cashSessionProperty().get());
            case UNAVAILABLE -> unavailable();
        };
    }

    private Node choice() {
        Label title = new Label(Texts.get("register.choose"));
        title.setStyle(TITLE);
        ListView<Register> list = new ListView<>(model.getRegisters());
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Register item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : describe(item));
            }
        });
        Button choose = new Button(Texts.get("register.choose.submit"));
        choose.disableProperty().bind(list.getSelectionModel().selectedItemProperty().isNull());
        choose.setOnAction(event -> model.choose(list.getSelectionModel().getSelectedItem()));
        return centred(title, list, choose);
    }

    private Node opening() {
        Label title = new Label(Texts.get("register.closed"));
        title.setStyle(TITLE);
        TextField openingFloat = new TextField();
        openingFloat.setPromptText(Texts.get("register.float"));
        openingFloat.textProperty().bindBidirectional(model.openingFloatProperty());
        openingFloat.setOnAction(event -> model.openRegister());
        Button submit = new Button(Texts.get("register.open.submit"));
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.disableProperty().bind(model.busyProperty());
        submit.setOnAction(event -> model.openRegister());
        return centred(title, openingFloat, submit);
    }

    private Node unavailable() {
        Button retry = new Button(Texts.get("register.retry"));
        retry.setOnAction(event -> model.load());
        return centred(retry);
    }

    private static Node centred(Node... content) {
        VBox box = new VBox(SPACING, content);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(FORM_WIDTH);
        return box;
    }

    private static String describe(Register register) {
        return register == null ? "" : Texts.get("register.label", register.storeName(), register.name());
    }
}
