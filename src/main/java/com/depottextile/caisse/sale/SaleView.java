package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.SaleLine;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

public class SaleView extends BorderPane {

    private static final double SPACING = 12;
    private static final double PAYMENT_WIDTH = 280;
    private static final double ACTIONS_WIDTH = 130;

    private final SaleViewModel model;
    private final TextField scan = new TextField();

    public SaleView(SaleViewModel model) {
        this.model = model;
        scan.setPromptText(Texts.get("sale.scan"));
        scan.textProperty().bindBidirectional(model.scanProperty());
        scan.setOnAction(event -> model.scan());
        model.busyProperty().addListener((property, before, busy) -> {
            if (!busy) {
                scan.requestFocus();
            }
        });
        setTop(scan);
        setCenter(basket());
        setRight(payment());
        BorderPane.setMargin(getCenter(), new Insets(SPACING, SPACING, 0, 0));
        BorderPane.setMargin(getRight(), new Insets(SPACING, 0, 0, 0));
    }

    private Node basket() {
        TableView<SaleLine> table = new TableView<>(model.getLines());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.getColumns().add(column("sale.column.article", SaleView::describe));
        table.getColumns().add(column("sale.column.price", line -> Money.format(line.unitPrice())));
        table.getColumns().add(column("sale.column.quantity", line -> String.valueOf(line.quantity())));
        table.getColumns().add(column("sale.column.total", line -> Money.format(line.lineTotal())));
        table.getColumns().add(actions());
        return table;
    }

    private Node payment() {
        Label total = new Label();
        total.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
        total.textProperty().bind(model.totalProperty());
        Button pay = button("sale.pay", model::pay);
        pay.setMaxWidth(Double.MAX_VALUE);
        Button abandon = button("sale.abandon", model::abandon);
        abandon.setMaxWidth(Double.MAX_VALUE);
        Label notice = new Label();
        notice.setWrapText(true);
        notice.setStyle("-fx-text-fill: #1b5e20; -fx-font-weight: bold;");
        notice.textProperty().bind(model.noticeProperty());
        Label message = new Label();
        message.setWrapText(true);
        message.setStyle("-fx-text-fill: #b00020;");
        message.textProperty().bind(model.messageProperty());
        VBox box = new VBox(SPACING, new Label(Texts.get("sale.total")), total, amount("sale.cash", true),
                amount("sale.card", false), pay, abandon, notice, message);
        box.setPrefWidth(PAYMENT_WIDTH);
        return box;
    }

    private TextField amount(String prompt, boolean cash) {
        TextField field = new TextField();
        field.setPromptText(Texts.get(prompt));
        field.textProperty().bindBidirectional(cash ? model.cashProperty() : model.cardProperty());
        field.setOnAction(event -> model.pay());
        return field;
    }

    private Button button(String text, Runnable action) {
        Button button = new Button(Texts.get(text));
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.run());
        return button;
    }

    private TableColumn<SaleLine, String> actions() {
        TableColumn<SaleLine, String> column = new TableColumn<>("");
        column.setMinWidth(ACTIONS_WIDTH);
        column.setMaxWidth(ACTIONS_WIDTH);
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || getTableRow().getItem() == null ? null : actionsOf(getTableRow().getItem()));
            }
        });
        return column;
    }

    private Node actionsOf(SaleLine line) {
        HBox buttons = new HBox(2, small("-", model::takeOff, line), small("+", model::add, line),
                small("x", model::remove, line));
        buttons.setAlignment(Pos.CENTER);
        return buttons;
    }

    private Button small(String sign, Consumer<SaleLine> action, SaleLine line) {
        Button button = new Button(sign);
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.accept(line));
        return button;
    }

    private static TableColumn<SaleLine, String> column(String title, Function<SaleLine, String> text) {
        TableColumn<SaleLine, String> column = new TableColumn<>(Texts.get(title));
        column.setCellValueFactory(cell -> new SimpleStringProperty(text.apply(cell.getValue())));
        column.setSortable(false);
        return column;
    }

    private static String describe(SaleLine line) {
        String sizeAndColour = Texts.get("sale.line.variant", orDash(line.size()), orDash(line.colour()));
        String variant = line.size() == null && line.colour() == null
                ? line.productName()
                : line.productName() + " - " + sizeAndColour;
        return line.insufficientStock() ? variant + " (" + Texts.get("sale.line.short-of-stock") + ")" : variant;
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }
}
