package com.depottextile.caisse.held;

import com.depottextile.caisse.api.HeldSale;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.sale.SaleViewModel;
import com.depottextile.caisse.ui.FormView;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class HeldSalesView extends VBox {

    private static final double SPACING = 8;
    private static final double LIST_HEIGHT = 80;

    public HeldSalesView(HeldSalesViewModel model, SaleViewModel sale) {
        super(SPACING);
        getStyleClass().add("card");
        Label title = FormView.message("strong");
        title.textProperty().bind(model.titleProperty());
        ListView<HeldSale> list = list(model);
        Button resume = new Button(Texts.get("held.resume"));
        resume.setMaxWidth(Double.MAX_VALUE);
        resume.setFocusTraversable(false);
        resume.disableProperty().bind(sale.busyProperty()
                .or(list.getSelectionModel().selectedItemProperty().isNull()));
        resume.setOnAction(event -> sale.resume(list.getSelectionModel().getSelectedItem().id()));
        getChildren().addAll(title, list, resume);
        VBox.setVgrow(list, Priority.ALWAYS);
    }

    private static ListView<HeldSale> list(HeldSalesViewModel model) {
        ListView<HeldSale> list = new ListView<>(model.getSales());
        list.setMinHeight(LIST_HEIGHT);
        list.setPrefHeight(LIST_HEIGHT);
        list.setFocusTraversable(false);
        list.setPlaceholder(FormView.soft("held.none"));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(HeldSale item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : HeldSalesViewModel.describe(item));
                setPrefWidth(0);
            }
        });
        return list;
    }
}
