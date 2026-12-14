package com.depottextile.caisse.ui;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

public final class AnimatedView {

    private static final Duration SHORT = Duration.millis(240);
    private static final double RISE = 10;

    private AnimatedView() {
    }

    public static void show(Pane holder, Node screen) {
        holder.getChildren().setAll(screen);
        FadeTransition fade = new FadeTransition(SHORT, screen);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition rise = new TranslateTransition(SHORT, screen);
        rise.setFromY(RISE);
        rise.setToY(0);
        new ParallelTransition(fade, rise).play();
    }
}
