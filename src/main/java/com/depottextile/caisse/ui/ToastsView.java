package com.depottextile.caisse.ui;

import javafx.animation.PauseTransition;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

public class ToastsView extends VBox {

    private static final Duration STAY = Duration.seconds(4);
    private static final double WIDTH = 340;
    private static final int MOST = 4;

    public ToastsView() {
        getStyleClass().add("toasts");
        setPickOnBounds(false);
        setAlignment(Pos.BOTTOM_LEFT);
        setMaxSize(WIDTH, Region.USE_PREF_SIZE);
    }

    public void refusalsOf(ObservableValue<String> refusals) {
        refusals.addListener((property, before, now) -> refuse(now));
    }

    public void noticesOf(ObservableValue<String> notices) {
        notices.addListener((property, before, now) -> say(now, "toast-ok"));
    }

    public void refuse(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        say(text, "toast-bad");
        Scene scene = getScene();
        Node faulty = scene == null ? null : scene.getFocusOwner();
        if (faulty != null) {
            AnimatedView.shake(faulty);
        }
    }

    private void say(String text, String kind) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Label toast = new Label(text);
        toast.getStyleClass().addAll("toast", kind);
        toast.setWrapText(true);
        toast.setMaxWidth(WIDTH);
        if (getChildren().size() >= MOST) {
            getChildren().remove(0);
        }
        getChildren().add(toast);
        AnimatedView.appear(toast);
        PauseTransition stay = new PauseTransition(STAY);
        stay.setOnFinished(done -> AnimatedView.fadeAway(toast, () -> getChildren().remove(toast)));
        stay.play();
    }
}
