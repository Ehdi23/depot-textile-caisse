package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.ShellView;
import java.util.UUID;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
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

public class ReceptionScanView extends VBox {

    private static final double SPACING = 12;
    private static final double NARROW = 84;
    private static final double MEDIUM = 124;
    private static final double REMOVE_WIDTH = 52;

    private final ReceptionScanViewModel model;
    private final Button back = new Button(Texts.get("reception.back"));
    private final Button sort = new Button(Texts.get("reception.to-sort"));
    private final TextField scan = new TextField();
    private UUID toFlash;

    public ReceptionScanView(ReceptionScanViewModel model, ShellView shell) {
        super(SPACING);
        this.model = model;
        back.getStyleClass().add("link");
        back.setFocusTraversable(false);
        Label title = FormView.title("reception.scan.title");
        title.textProperty().bind(model.titleProperty());
        scan.getStyleClass().add("scan-field");
        scan.setPromptText(Texts.get("reception.scan.prompt"));
        scan.textProperty().bindBidirectional(model.codeProperty());
        scan.setOnAction(event -> model.scan());
        Label summary = new Label();
        summary.getStyleClass().add("soft");
        summary.textProperty().bind(model.summaryProperty());
        Node table = table();
        VBox.setVgrow(table, Priority.ALWAYS);
        getChildren().addAll(back, heading(title), context(), scan, table, summary);
        model.flashedProperty().addListener((property, before, now) -> toFlash = now);
        model.busyProperty().addListener((property, was, busy) -> focusScanWhenFree(busy));
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(model.noticeProperty());
    }

    private HBox heading(Label title) {
        sort.getStyleClass().add("primary");
        sort.setFocusTraversable(false);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        return new HBox(SPACING, title, gap, sort);
    }

    public void onSort(Runnable action) {
        sort.setOnAction(event -> action.run());
    }

    public void onBack(Runnable action) {
        back.setOnAction(event -> action.run());
    }

    public void focusScan() {
        scan.requestFocus();
    }

    private void focusScanWhenFree(boolean busy) {
        if (!busy) {
            scan.requestFocus();
        }
    }

    private Node context() {
        TextField pieces = new TextField();
        pieces.textProperty().bindBidirectional(model.piecesPerCartonProperty());
        pieces.setMaxWidth(MEDIUM);
        Node brand = FormView.labelled("reception.brand", typedOrChosen(model.getBrands(), model.brandProperty()));
        Node category = FormView.labelled("reception.category",
                typedOrChosen(model.getCategories(), model.categoryProperty()));
        HBox.setHgrow(brand, Priority.ALWAYS);
        HBox.setHgrow(category, Priority.ALWAYS);
        HBox context = new HBox(SPACING, brand, category, FormView.labelled("reception.pieces", pieces));
        context.getStyleClass().addAll("card", "form");
        context.setMaxWidth(Double.MAX_VALUE);
        return context;
    }

    private static ComboBox<String> typedOrChosen(ObservableList<String> names, StringProperty value) {
        ComboBox<String> choice = new ComboBox<>(names);
        choice.setEditable(true);
        choice.setMaxWidth(Double.MAX_VALUE);
        choice.getEditor().setPromptText(Texts.get("reception.type-or-choose"));
        choice.getEditor().textProperty().bindBidirectional(value);
        return choice;
    }

    private Node table() {
        TableView<ReceptionLine> table = new TableView<>(model.getLines());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(FormView.soft("reception.scan.empty"));
        table.setFocusTraversable(false);
        table.setRowFactory(view -> flashingRow());
        table.getColumns().add(fixed(text("reception.column.carton", ReceptionLines::codeOf), MEDIUM));
        table.getColumns().add(text("reception.column.brand", line -> line.brand().name()));
        table.getColumns().add(text("reception.column.category", ReceptionLines::categoryOf));
        table.getColumns().add(numeric(text("reception.column.expected", ReceptionLines::expectedOf)));
        table.getColumns().add(fixed(drawn("reception.column.cartons", this::stepper), MEDIUM));
        table.getColumns().add(fixed(drawn("reception.column.pieces", this::pieces), NARROW));
        table.getColumns().add(numeric(drawn("reception.column.scanned", ReceptionScanView::scanned)));
        TableColumn<ReceptionLine, String> remove = fixed(drawn("manage.nothing", this::remover), REMOVE_WIDTH);
        remove.setText("");
        remove.getStyleClass().add("centred");
        table.getColumns().add(remove);
        return table;
    }

    private TableRow<ReceptionLine> flashingRow() {
        return new TableRow<>() {
            @Override
            protected void updateItem(ReceptionLine line, boolean empty) {
                super.updateItem(line, empty);
                if (line != null && line.id().equals(toFlash)) {
                    toFlash = null;
                    AnimatedView.flash(this);
                }
            }
        };
    }

    private Node stepper(ReceptionLine line) {
        Label count = new Label(String.valueOf(line.cartons().count()));
        count.getStyleClass().add("stepper-value");
        HBox stepper = new HBox(small("sale.line.less", () -> model.changeCartons(line, -1)), count,
                small("sale.line.more", () -> model.changeCartons(line, 1)));
        stepper.getStyleClass().add("stepper");
        stepper.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return stepper;
    }

    private Node pieces(ReceptionLine line) {
        TextField pieces = new TextField(String.valueOf(line.cartons().piecesPerCarton()));
        pieces.setOnAction(event -> model.changePieces(line, pieces.getText()));
        pieces.focusedProperty().addListener((property, was, focused) -> {
            if (!focused) {
                model.changePieces(line, pieces.getText());
            }
        });
        return pieces;
    }

    private static Node scanned(ReceptionLine line) {
        Label scanned = new Label(ReceptionLines.scannedOf(line));
        scanned.getStyleClass().add(ReceptionLines.differs(line) ? "message-bad" : "strong");
        return scanned;
    }

    private Node remover(ReceptionLine line) {
        Button remove = small("sale.line.remove", () -> model.remove(line));
        remove.getStyleClass().add("danger");
        return remove;
    }

    private Button small(String key, Runnable action) {
        Button button = new Button(Texts.get(key));
        button.getStyleClass().add("icon");
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setFocusTraversable(false);
        button.disableProperty().bind(model.busyProperty());
        button.setOnAction(event -> action.run());
        return button;
    }

    private static TableColumn<ReceptionLine, String> numeric(TableColumn<ReceptionLine, String> column) {
        column.getStyleClass().add("numeric");
        return fixed(column, NARROW);
    }

    private static TableColumn<ReceptionLine, String> text(String key, Function<ReceptionLine, String> text) {
        TableColumn<ReceptionLine, String> column = new TableColumn<>(Texts.get(key));
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    private static TableColumn<ReceptionLine, String> fixed(TableColumn<ReceptionLine, String> column, double width) {
        column.setMinWidth(width);
        column.setMaxWidth(width);
        return column;
    }

    private static TableColumn<ReceptionLine, String> drawn(String key, Function<ReceptionLine, Node> drawing) {
        TableColumn<ReceptionLine, String> column = text(key, line -> "");
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                ReceptionLine line = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(line == null ? null : drawing.apply(line));
            }
        });
        return column;
    }
}
