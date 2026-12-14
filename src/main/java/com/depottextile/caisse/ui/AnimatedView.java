package com.depottextile.caisse.ui;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.value.WritableValue;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

public final class AnimatedView {

    private static final Duration SHORT = Duration.millis(240);
    private static final Duration LONG = Duration.millis(360);
    private static final Duration SHAKE_STEP = Duration.millis(60);
    private static final double RISE = 10;
    private static final double SWING = 7;
    private static final double DIM = 0.25;
    private static final int SHAKES = 6;

    private AnimatedView() {
    }

    public static void show(Pane holder, Node screen) {
        holder.getChildren().setAll(screen);
        appear(screen);
    }

    public static void appear(Node node) {
        FadeTransition fade = new FadeTransition(SHORT, node);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition rise = new TranslateTransition(SHORT, node);
        rise.setFromY(RISE);
        rise.setToY(0);
        new ParallelTransition(fade, rise).play();
    }

    public static void flash(Node node) {
        FadeTransition flash = new FadeTransition(SHORT.multiply(2), node);
        flash.setFromValue(DIM);
        flash.setToValue(1);
        TranslateTransition slide = new TranslateTransition(SHORT, node);
        slide.setFromX(-RISE);
        slide.setToX(0);
        new ParallelTransition(flash, slide).play();
    }

    public static void shake(Node node) {
        TranslateTransition shake = new TranslateTransition(SHAKE_STEP, node);
        shake.setFromX(-SWING);
        shake.setToX(SWING);
        shake.setCycleCount(SHAKES);
        shake.setAutoReverse(true);
        shake.setInterpolator(Interpolator.EASE_BOTH);
        shake.setOnFinished(done -> node.setTranslateX(0));
        shake.play();
    }

    public static void fadeAway(Node node, Runnable then) {
        FadeTransition fade = new FadeTransition(SHORT, node);
        fade.setToValue(0);
        fade.setOnFinished(done -> then.run());
        fade.play();
    }

    public static Timeline glide(WritableValue<Number> value, double target) {
        Timeline glide = new Timeline(new KeyFrame(LONG,
                new KeyValue(value, target, Interpolator.EASE_OUT)));
        glide.play();
        return glide;
    }
}
