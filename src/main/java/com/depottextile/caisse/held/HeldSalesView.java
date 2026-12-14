package com.depottextile.caisse.held;

import com.depottextile.caisse.api.HeldSale;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.sale.SaleViewModel;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

public class HeldSalesView extends VBox {

    private static final double SPACING = 12;
    private static final double WIDTH = 280;

    public HeldSalesView(HeldSalesViewModel model, SaleViewModel sale) {
        super(SPACING);
        TextField label = new TextField();
        label.setPromptText(Texts.get("held.label"));
        label.textProperty().bindBidirectional(model.labelProperty());
        label.setOnAction(event -> sale.hold(model.labelProperty().get()));
        Button hold = new Button(Texts.get("held.hold"));
        hold.setMaxWidth(Double.MAX_VALUE);
        hold.disableProperty().bind(sale.busyProperty());
        hold.setOnAction(event -> sale.hold(model.labelProperty().get()));
        Label title = new Label();
        title.setStyle("-fx-font-weight: bold;");
        title.textProperty().bind(model.titleProperty());
        ListView<HeldSale> list = list(model);
        Button resume = new Button(Texts.get("held.resume"));
        resume.setMaxWidth(Double.MAX_VALUE);
        resume.disableProperty().bind(sale.busyProperty()
                .or(list.getSelectionModel().selectedItemProperty().isNull()));
        resume.setOnAction(event -> sale.resume(list.getSelectionModel().getSelectedItem().id()));
        getChildren().addAll(label, hold, title, list, resume, message(model));
        VBox.setVgrow(list, Priority.ALWAYS);
        setPrefWidth(WIDTH);
        setPadding(new Insets(SPACING, 0, 0, SPACING));
    }

    private static Label message(HeldSalesViewModel model) {
        Label message = new Label();
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: #b00020;");
        message.textProperty().bind(model.messageProperty());
        return message;
    }

    private static ListView<HeldSale> list(HeldSalesViewModel model) {
        ListView<HeldSale> list = new ListView<>(model.getSales());
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(HeldSale item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : HeldSalesViewModel.describe(item));
            }
        });
        return list;
    }
}
