package com.depottextile.caisse.ui;

import com.depottextile.caisse.i18n.Texts;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class FormView extends VBox {

    private static final double WIDTH = 340;
    private static final double LABEL_GAP = 4;

    public FormView(Node... content) {
        super(content);
        getStyleClass().addAll("card", "form");
        setMaxSize(WIDTH, Region.USE_PREF_SIZE);
    }

    public static Label title(String key) {
        Label title = new Label(Texts.get(key));
        title.getStyleClass().add("title");
        return title;
    }

    public static Label soft(String key) {
        Label label = new Label(Texts.get(key));
        label.getStyleClass().add("soft");
        label.setWrapText(true);
        return label;
    }

    public static Label text(String sentence) {
        Label label = new Label(sentence);
        label.setWrapText(true);
        return label;
    }

    public static VBox labelled(String key, Node field) {
        Label label = new Label(Texts.get(key));
        label.getStyleClass().add("field-label");
        return new VBox(LABEL_GAP, label, field);
    }

    public static Label message(String styleClass) {
        Label message = new Label();
        message.getStyleClass().add(styleClass);
        message.setWrapText(true);
        message.managedProperty().bind(message.textProperty().isNotEmpty());
        return message;
    }
}
