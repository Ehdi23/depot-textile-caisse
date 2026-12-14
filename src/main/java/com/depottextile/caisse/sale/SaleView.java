package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.SaleLine;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.ui.FormView;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class SaleView extends VBox {

    private static final double SPACING = 12;
    private static final double AMOUNT_WIDTH = 120;
    private static final double QUANTITY_WIDTH = 60;
    private static final double ACTIONS_WIDTH = 128;

    private final SaleViewModel model;
    private final TextField scan = new TextField();

    public SaleView(SaleViewModel model) {
        super(SPACING);
        this.model = model;
        scan.getStyleClass().add("scan-field");
        scan.setPromptText(Texts.get("sale.scan"));
        scan.textProperty().bindBidirectional(model.scanProperty());
        scan.setOnAction(event -> model.scan());
        model.busyProperty().addListener((property, before, busy) -> {
            if (!busy) {
                scan.requestFocus();
            }
        });
        Node basket = basket();
        VBox.setVgrow(basket, Priority.ALWAYS);
        getChildren().addAll(scan, basket);
    }

    private Node basket() {
        TableView<SaleLine> table = new TableView<>(model.getLines());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(emptyBasket());
        table.getColumns().add(column("sale.column.article", SaleView::describe));
        table.getColumns().add(amount("sale.column.price", line -> Money.format(line.unitPrice())));
        TableColumn<SaleLine, String> quantity = amount("sale.column.quantity",
                line -> String.valueOf(line.quantity()));
        quantity.setMinWidth(QUANTITY_WIDTH);
        quantity.setMaxWidth(QUANTITY_WIDTH);
        table.getColumns().add(quantity);
        TableColumn<SaleLine, String> total = amount("sale.column.total", line -> Money.format(line.lineTotal()));
        total.getStyleClass().add("strong");
        table.getColumns().add(total);
        table.getColumns().add(actions());
        return table;
    }

    private static Node emptyBasket() {
        Label icon = new Label(Texts.get("sale.empty.sign"));
        icon.getStyleClass().add("placeholder-icon");
        VBox box = new VBox(icon, FormView.title("sale.empty.title"), FormView.soft("sale.empty.hint"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private TableColumn<SaleLine, String> actions() {
        TableColumn<SaleLine, String> column = new TableColumn<>("");
        column.setMinWidth(ACTIONS_WIDTH);
        column.setMaxWidth(ACTIONS_WIDTH);
        column.setSortable(false);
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
        Button remove = small("sale.line.remove", model::remove, line);
        remove.getStyleClass().add("danger");
        HBox buttons = new HBox(2, small("sale.line.less", model::takeOff, line),
                small("sale.line.more", model::add, line), remove);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        return buttons;
    }

    private Button small(String sign, Consumer<SaleLine> action, SaleLine line) {
        Button button = new Button(Texts.get(sign));
        button.getStyleClass().add("icon");
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setFocusTraversable(false);
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.accept(line));
        return button;
    }

    private static TableColumn<SaleLine, String> amount(String title, Function<SaleLine, String> text) {
        TableColumn<SaleLine, String> column = column(title, text);
        column.getStyleClass().add("numeric");
        column.setMinWidth(AMOUNT_WIDTH);
        column.setMaxWidth(AMOUNT_WIDTH);
        return column;
    }

    private static TableColumn<SaleLine, String> column(String title, Function<SaleLine, String> text) {
        TableColumn<SaleLine, String> column = new TableColumn<>(Texts.get(title));
        column.setCellValueFactory(cell -> new SimpleStringProperty(text.apply(cell.getValue())));
        column.setSortable(false);
        column.setReorderable(false);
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
