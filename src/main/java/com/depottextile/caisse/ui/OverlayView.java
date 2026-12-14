package com.depottextile.caisse.ui;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;

public class OverlayView extends StackPane {

    private Runnable whenClosed = () -> { };

    public OverlayView() {
        getStyleClass().add("veil");
        setVisible(false);
        setOnMouseClicked(click -> {
            if (click.getTarget() == this) {
                close();
            }
        });
        sceneProperty().addListener((property, before, now) -> listenForEscape(now));
    }

    public void whenClosed(Runnable action) {
        whenClosed = action;
    }

    public boolean isOpen() {
        return isVisible();
    }

    public void open(Node dialog) {
        getChildren().setAll(dialog);
        setVisible(true);
        AnimatedView.appear(dialog);
        dialog.requestFocus();
    }

    public void close() {
        if (!isVisible()) {
            return;
        }
        setVisible(false);
        getChildren().clear();
        whenClosed.run();
    }

    private void listenForEscape(Scene scene) {
        if (scene != null) {
            scene.addEventFilter(KeyEvent.KEY_PRESSED, key -> {
                if (key.getCode() == KeyCode.ESCAPE && isVisible()) {
                    close();
                    key.consume();
                }
            });
        }
    }
}
