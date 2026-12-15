package com.depottextile.caisse.ui;

import com.depottextile.caisse.api.Cashier;
import com.depottextile.caisse.i18n.Texts;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableBooleanValue;
import javafx.beans.value.ObservableValue;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Duration;

public class TopBarView extends HBox {

    private static final PseudoClass DOWN = PseudoClass.getPseudoClass("down");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private final Button logOut = new Button(Texts.get("register.log-out"));

    public TopBarView(Cashier cashier, ObservableValue<String> register, ObservableBooleanValue reachable) {
        getStyleClass().add("top-bar");
        Label brand = new Label(Texts.get("app.brand"));
        brand.getStyleClass().add("brand");
        Label accent = new Label(Texts.get("app.brand.accent"));
        accent.getStyleClass().add("brand-accent");
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        logOut.getStyleClass().add("ghost");
        HBox name = new HBox(2, brand, accent);
        name.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(name, who(cashier), where(register), gap, server(reachable), clock(), logOut);
    }

    public void offer(Button action) {
        action.getStyleClass().add("ghost");
        action.setFocusTraversable(false);
        getChildren().add(getChildren().indexOf(logOut), action);
    }

    public void onLogOut(Runnable action) {
        logOut.setOnAction(event -> action.run());
    }

    private static HBox who(Cashier cashier) {
        Label avatar = new Label(cashier.initials());
        avatar.getStyleClass().add("avatar");
        HBox chip = new HBox(avatar, new Label(cashier.displayName()));
        chip.getStyleClass().add("chip");
        return chip;
    }

    private static HBox where(ObservableValue<String> register) {
        Label name = new Label();
        name.textProperty().bind(register);
        HBox chip = new HBox(name);
        chip.getStyleClass().addAll("chip", "chip-plain");
        chip.visibleProperty().bind(name.textProperty().isNotEmpty());
        chip.managedProperty().bind(chip.visibleProperty());
        return chip;
    }

    private static HBox server(ObservableBooleanValue reachable) {
        Label dot = new Label();
        dot.getStyleClass().add("dot");
        Label state = new Label();
        state.textProperty().bind(Bindings.when(reachable).then(Texts.get("server.reachable"))
                .otherwise(Texts.get("server.unreachable")));
        HBox chip = new HBox(dot, state);
        chip.getStyleClass().add("chip");
        reachable.addListener((property, before, now) -> chip.pseudoClassStateChanged(DOWN, !now));
        chip.pseudoClassStateChanged(DOWN, !reachable.get());
        return chip;
    }

    private static HBox clock() {
        Label time = new Label(LocalTime.now().format(CLOCK));
        Timeline ticking = new Timeline(new KeyFrame(Duration.seconds(1),
                tick -> time.setText(LocalTime.now().format(CLOCK))));
        ticking.setCycleCount(Animation.INDEFINITE);
        ticking.play();
        HBox chip = new HBox(time);
        chip.getStyleClass().addAll("chip", "chip-plain");
        return chip;
    }
}
