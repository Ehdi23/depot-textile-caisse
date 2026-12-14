package com.depottextile.caisse.ui;

import com.depottextile.caisse.i18n.Texts;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

public class DialogView extends FormView {

    private static final double SPACING = 8;

    private final HBox actions = new HBox(SPACING);

    public DialogView(String titleKey, Node... content) {
        super(FormView.title(titleKey));
        getStyleClass().add("dialog");
        getChildren().addAll(content);
        actions.setAlignment(Pos.CENTER_RIGHT);
        getChildren().add(actions);
    }

    public DialogView cancel(String key, Runnable action) {
        actions.getChildren().add(button(key, action));
        return this;
    }

    public DialogView confirm(String key, Runnable action) {
        Button confirm = button(key, action);
        confirm.getStyleClass().add("primary");
        confirm.setDefaultButton(true);
        actions.getChildren().add(confirm);
        return this;
    }

    private static Button button(String key, Runnable action) {
        Button button = new Button(Texts.get(key));
        button.setOnAction(event -> action.run());
        return button;
    }
}
