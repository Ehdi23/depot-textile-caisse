package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import java.util.function.Consumer;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class NamesView extends VBox {

    private static final double SPACING = 12;
    private static final double ACTIONS_WIDTH = 230;

    private final NamesViewModel model;
    private final OverlayView overlay;
    private final String keys;

    public NamesView(NamesViewModel model, ShellView shell, String keys) {
        super(SPACING);
        this.model = model;
        this.overlay = shell.overlay();
        this.keys = keys;
        Button add = new Button(Texts.get(keys + ".add"));
        add.getStyleClass().add("primary");
        add.setFocusTraversable(false);
        add.disableProperty().bind(model.busyProperty());
        add.setOnAction(event -> ask(keys + ".add", "", model::add));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, FormView.title(keys), gap, add);
        heading.setAlignment(Pos.CENTER_LEFT);
        Node table = table();
        VBox.setVgrow(table, Priority.ALWAYS);
        getChildren().addAll(heading, table);
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(model.noticeProperty());
    }

    private Node table() {
        TableView<Named> table = new TableView<>(model.getNames());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(FormView.soft(keys + ".none"));
        table.setFocusTraversable(false);
        TableColumn<Named, String> name = column("manage.names.name");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        TableColumn<Named, String> actions = column("manage.nothing");
        actions.setText("");
        actions.setMinWidth(ACTIONS_WIDTH);
        actions.setMaxWidth(ACTIONS_WIDTH);
        actions.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                Named named = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(named == null ? null : actionsOn(named));
            }
        });
        table.getColumns().add(name);
        table.getColumns().add(actions);
        return table;
    }

    private static TableColumn<Named, String> column(String key) {
        TableColumn<Named, String> column = new TableColumn<>(Texts.get(key));
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    private HBox actionsOn(Named named) {
        Button rename = small("manage.names.rename");
        rename.setOnAction(event -> ask("manage.names.rename", named.name(), typed -> model.rename(named, typed)));
        Button remove = small("manage.names.remove");
        remove.getStyleClass().add("danger");
        remove.setOnAction(event -> overlay.open(new DialogView("manage.names.remove.title",
                FormView.text(Texts.get("manage.names.remove.text", named.name())))
                .cancel("dialog.cancel", overlay::close)
                .confirm("manage.names.remove", () -> {
                    overlay.close();
                    model.remove(named);
                })));
        HBox both = new HBox(SPACING / 2, rename, remove);
        both.setAlignment(Pos.CENTER_RIGHT);
        return both;
    }

    private Button small(String key) {
        Button button = new Button(Texts.get(key));
        button.getStyleClass().add("small");
        button.setFocusTraversable(false);
        button.disableProperty().bind(model.busyProperty());
        return button;
    }

    private void ask(String titleKey, String known, Consumer<String> then) {
        TextField name = new TextField(known);
        Runnable confirm = () -> {
            overlay.close();
            then.accept(name.getText());
        };
        name.setOnAction(event -> confirm.run());
        overlay.open(new DialogView(titleKey, FormView.labelled("manage.names.name", name))
                .cancel("dialog.cancel", overlay::close)
                .confirm("dialog.save", confirm));
        name.requestFocus();
    }
}
