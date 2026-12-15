package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ReceptionSummary;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import java.util.List;
import java.util.stream.Collectors;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class ReceptionsView extends VBox {

    private static final double SPACING = 12;

    private final ReceptionsViewModel model;
    private final OverlayView overlay;

    public ReceptionsView(ReceptionsViewModel model, ShellView shell) {
        super(SPACING);
        this.model = model;
        this.overlay = shell.overlay();
        Button create = new Button(Texts.get("reception.new"));
        create.getStyleClass().add("primary");
        create.setFocusTraversable(false);
        create.disableProperty().bind(model.busyProperty());
        create.setOnAction(event -> ask());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, FormView.title("reception.title"), gap, create);
        heading.setAlignment(Pos.CENTER_LEFT);
        VBox tiles = new VBox(SPACING);
        Runnable draw = () -> tiles.getChildren().setAll(model.getReceptions().isEmpty()
                ? List.<Node>of(FormView.soft("reception.none"))
                : model.getReceptions().stream().map(this::tile).collect(Collectors.toList()));
        model.getReceptions().addListener((ListChangeListener<ReceptionSummary>) change -> draw.run());
        draw.run();
        ScrollPane scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(heading, scroll);
        shell.toasts().refusalsOf(model.messageProperty());
    }

    private Node tile(ReceptionSummary reception) {
        Label icon = new Label(Texts.get("reception.sign"));
        icon.getStyleClass().add("tile-icon");
        Button tile = new Button(reception.label() + "\n" + ReceptionsViewModel.describe(reception), icon);
        tile.getStyleClass().add("tile");
        tile.setMaxWidth(Double.MAX_VALUE);
        tile.setFocusTraversable(false);
        tile.setOnAction(event -> model.open(reception.id()));
        return tile;
    }

    private void ask() {
        TextField name = new TextField();
        Runnable confirm = () -> {
            overlay.close();
            model.create(name.getText());
        };
        name.setOnAction(event -> confirm.run());
        overlay.open(new DialogView("reception.new.title", FormView.labelled("reception.new.name", name),
                FormView.soft("reception.new.hint"))
                .cancel("dialog.cancel", overlay::close)
                .confirm("reception.open", confirm));
        name.requestFocus();
    }
}
