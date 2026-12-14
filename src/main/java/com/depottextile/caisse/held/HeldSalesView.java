package com.depottextile.caisse.held;

import com.depottextile.caisse.api.HeldSale;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.sale.SaleViewModel;
import com.depottextile.caisse.ui.FormView;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class HeldSalesView extends VBox {

    private static final double SPACING = 8;
    private static final double LIST_HEIGHT = 70;

    public HeldSalesView(HeldSalesViewModel model, SaleViewModel sale) {
        super(SPACING);
        getStyleClass().add("card");
        TextField label = new TextField();
        label.setPromptText(Texts.get("held.label"));
        label.textProperty().bindBidirectional(model.labelProperty());
        label.setOnAction(event -> sale.hold(model.labelProperty().get()));
        Button hold = new Button(Texts.get("held.hold"));
        hold.setMinWidth(Region.USE_PREF_SIZE);
        hold.disableProperty().bind(sale.busyProperty());
        hold.setOnAction(event -> sale.hold(model.labelProperty().get()));
        Label title = FormView.message("strong");
        title.textProperty().bind(model.titleProperty());
        ListView<HeldSale> list = list(model);
        Button resume = new Button(Texts.get("held.resume"));
        resume.setMaxWidth(Double.MAX_VALUE);
        resume.disableProperty().bind(sale.busyProperty()
                .or(list.getSelectionModel().selectedItemProperty().isNull()));
        resume.setOnAction(event -> sale.resume(list.getSelectionModel().getSelectedItem().id()));
        Label message = FormView.message("message-bad");
        message.textProperty().bind(model.messageProperty());
        HBox.setHgrow(label, Priority.ALWAYS);
        getChildren().addAll(title, list, resume, new HBox(SPACING, label, hold), message);
        VBox.setVgrow(list, Priority.ALWAYS);
    }

    private static ListView<HeldSale> list(HeldSalesViewModel model) {
        ListView<HeldSale> list = new ListView<>(model.getSales());
        list.setMinHeight(LIST_HEIGHT);
        list.setPrefHeight(LIST_HEIGHT);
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
