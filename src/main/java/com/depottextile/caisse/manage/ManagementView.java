package com.depottextile.caisse.manage;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.AnimatedView;
import java.util.function.Supplier;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class ManagementView extends HBox {

    private static final double RAIL_WIDTH = 180;

    private final VBox rail = new VBox();
    private final StackPane content = new StackPane();
    private final ToggleGroup sections = new ToggleGroup();

    public ManagementView() {
        rail.getStyleClass().add("rail");
        rail.setMinWidth(RAIL_WIDTH);
        rail.setPrefWidth(RAIL_WIDTH);
        content.getStyleClass().add("work");
        HBox.setHgrow(content, Priority.ALWAYS);
        getChildren().addAll(rail, content);
    }

    public ManagementView under(String key) {
        Label heading = new Label(Texts.get(key));
        heading.getStyleClass().add("rail-heading");
        rail.getChildren().add(heading);
        return this;
    }

    public ManagementView with(String key, Supplier<Node> screen) {
        ToggleButton section = new ToggleButton(Texts.get(key));
        section.getStyleClass().add("rail-entry");
        section.setMaxWidth(Double.MAX_VALUE);
        section.setFocusTraversable(false);
        section.setToggleGroup(sections);
        section.setOnAction(event -> {
            section.setSelected(true);
            AnimatedView.show(content, screen.get());
        });
        rail.getChildren().add(section);
        if (sections.getToggles().size() == 1) {
            section.fire();
        }
        return this;
    }
}
