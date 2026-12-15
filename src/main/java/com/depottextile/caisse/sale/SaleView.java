package com.depottextile.caisse.sale;

import com.depottextile.caisse.api.SaleLine;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.FormView;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class SaleView extends VBox {

    private static final double SPACING = 12;
    private static final double AMOUNT_WIDTH = 112;
    private static final double QUANTITY_WIDTH = 116;
    private static final double REMOVE_WIDTH = 52;

    private final SaleViewModel model;
    private final TextField scan = new TextField();
    private final Set<UUID> changed = new HashSet<>();
    private List<SaleLine> before = List.of();

    public SaleView(SaleViewModel model) {
        super(SPACING);
        this.model = model;
        scan.getStyleClass().add("scan-field");
        scan.setPromptText(Texts.get("sale.scan.shortcut"));
        scan.textProperty().bindBidirectional(model.scanProperty());
        scan.setOnAction(event -> model.scan());
        model.busyProperty().addListener((property, was, busy) -> {
            if (!busy) {
                focusScan();
            }
        });
        model.getLines().addListener((ListChangeListener<SaleLine>) change -> {
            changed.addAll(ChangedLines.between(before, model.getLines()));
            before = List.copyOf(model.getLines());
        });
        Node basket = basket();
        VBox.setVgrow(basket, Priority.ALWAYS);
        getChildren().addAll(scan, basket);
    }

    public void focusScan() {
        scan.requestFocus();
    }

    private Node basket() {
        TableView<SaleLine> table = new TableView<>(model.getLines());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(emptyBasket());
        table.setFocusTraversable(false);
        table.setRowFactory(view -> flashingRow());
        table.getColumns().add(article());
        table.getColumns().add(amount("sale.column.price", line -> Money.format(line.unitPrice())));
        table.getColumns().add(quantity());
        TableColumn<SaleLine, String> total = amount("sale.column.total", line -> Money.format(line.lineTotal()));
        total.getStyleClass().add("strong");
        table.getColumns().add(total);
        table.getColumns().add(actions());
        return table;
    }

    private TableRow<SaleLine> flashingRow() {
        return new TableRow<>() {
            @Override
            protected void updateItem(SaleLine line, boolean empty) {
                super.updateItem(line, empty);
                if (line != null && changed.remove(line.id())) {
                    AnimatedView.flash(this);
                }
            }
        };
    }

    private static Node emptyBasket() {
        Label icon = new Label(Texts.get("sale.empty.sign"));
        icon.getStyleClass().add("placeholder-icon");
        VBox box = new VBox(icon, FormView.title("sale.empty.title"), FormView.soft("sale.empty.hint"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static TableColumn<SaleLine, String> article() {
        TableColumn<SaleLine, String> column = column("sale.column.article", SaleView::describe);
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                SaleLine line = empty || getTableRow() == null ? null : getTableRow().getItem();
                boolean lacking = line != null && line.insufficientStock();
                setText(lacking ? null : name);
                setGraphic(lacking ? new VBox(new Label(name), shortOfStock()) : null);
            }
        });
        return column;
    }

    private static Label shortOfStock() {
        Label badge = new Label(Texts.get("sale.line.short-of-stock"));
        badge.getStyleClass().add("badge");
        badge.setMinWidth(Region.USE_PREF_SIZE);
        return badge;
    }

    private TableColumn<SaleLine, String> quantity() {
        return withButtons(Texts.get("sale.column.quantity"), QUANTITY_WIDTH, this::stepper);
    }

    private TableColumn<SaleLine, String> actions() {
        return withButtons("", REMOVE_WIDTH, line -> {
            Button remove = small("sale.line.remove", model::remove, line);
            remove.getStyleClass().add("danger");
            return remove;
        });
    }

    private Node stepper(SaleLine line) {
        Label quantity = new Label(String.valueOf(line.quantity()));
        quantity.getStyleClass().add("stepper-value");
        HBox stepper = new HBox(small("sale.line.less", model::takeOff, line), quantity,
                small("sale.line.more", model::add, line));
        stepper.getStyleClass().add("stepper");
        stepper.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return stepper;
    }

    private static TableColumn<SaleLine, String> withButtons(String title, double width, Function<SaleLine, Node> of) {
        TableColumn<SaleLine, String> column = new TableColumn<>(title);
        column.getStyleClass().add("centred");
        column.setMinWidth(width);
        column.setMaxWidth(width);
        column.setSortable(false);
        column.setReorderable(false);
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || getTableRow().getItem() == null ? null : of.apply(getTableRow().getItem()));
            }
        });
        return column;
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
        if (line.size() == null && line.colour() == null) {
            return line.productName();
        }
        return line.productName() + " - " + Texts.get("sale.line.variant", orDash(line.size()), orDash(line.colour()));
    }

    private static String orDash(String value) {
        return value == null ? "-" : value;
    }
}
