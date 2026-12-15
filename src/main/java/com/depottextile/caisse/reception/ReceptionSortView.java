package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.LineRef;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ObservableValue;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class ReceptionSortView extends VBox {

    private static final double SPACING = 12;
    private static final double NARROW = 76;
    private static final double MEDIUM = 96;

    private final ReceptionSortViewModel model;
    private final LineSortViewModel sorting;
    private final OverlayView overlay;
    private final Button back = new Button(Texts.get("sort.back"));

    public ReceptionSortView(ReceptionSortViewModel model, LineSortViewModel sorting, ShellView shell) {
        super(SPACING);
        this.model = model;
        this.sorting = sorting;
        this.overlay = shell.overlay();
        back.getStyleClass().add("link");
        back.setFocusTraversable(false);
        Node table = table();
        VBox.setVgrow(table, Priority.ALWAYS);
        getChildren().addAll(back, heading(), facts(), filters(), table);
        sorting.whenSaved(reception -> {
            overlay.close();
            model.show(reception);
        });
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(model.noticeProperty());
        shell.toasts().refusalsOf(sorting.messageProperty());
    }

    private HBox heading() {
        Label title = FormView.title("sort.filter.all");
        title.textProperty().bind(model.titleProperty());
        Button validate = new Button(Texts.get("sort.validate"));
        validate.getStyleClass().add("primary");
        validate.setFocusTraversable(false);
        validate.disableProperty().bind(model.busyProperty());
        validate.setOnAction(event -> model.validate());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, title, gap, validate);
        heading.setAlignment(Pos.CENTER_LEFT);
        return heading;
    }

    public void onBack(Runnable action) {
        back.setOnAction(event -> action.run());
    }

    private HBox facts() {
        HBox facts = new HBox(SPACING, fact("sort.fact.announced", model.announcedProperty()),
                fact("sort.fact.counted", model.countedProperty()), fact("sort.fact.gap", model.gapProperty()),
                fact("sort.fact.left", model.leftProperty()));
        facts.getStyleClass().addAll("card", "facts");
        return facts;
    }

    private static VBox fact(String key, ObservableValue<String> value) {
        Label shown = new Label();
        shown.getStyleClass().add("fact");
        shown.textProperty().bind(value);
        VBox fact = FormView.labelled(key, shown);
        HBox.setHgrow(fact, Priority.ALWAYS);
        fact.setMaxWidth(Double.MAX_VALUE);
        return fact;
    }

    private FlowPane filters() {
        FlowPane chips = new FlowPane(SPACING / 2, SPACING / 2);
        Runnable draw = () -> chips.getChildren().setAll(model.getFilters().stream().map(this::chip)
                .collect(Collectors.toList()));
        model.getFilters().addListener((ListChangeListener<Named>) change -> draw.run());
        model.filterProperty().addListener((property, before, now) -> draw.run());
        draw.run();
        return chips;
    }

    private ToggleButton chip(Named filter) {
        ToggleButton chip = new ToggleButton(filter.name());
        chip.getStyleClass().add("filter-chip");
        chip.setFocusTraversable(false);
        chip.setSelected(filter == model.filterProperty().get());
        chip.setOnAction(event -> model.filterProperty().set(filter));
        return chip;
    }

    private Node table() {
        TableView<ReceptionLine> table = new TableView<>(model.getShown());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(FormView.soft("sort.none"));
        table.setFocusTraversable(false);
        table.getColumns().add(drawn("reception.column.brand", ReceptionSortView::brand));
        table.getColumns().add(text("reception.column.category", ReceptionLines::categoryOf));
        table.getColumns().add(numeric("sort.column.announced", line -> String.valueOf(line.quantities().announced())));
        table.getColumns().add(numeric("sort.column.counted", line -> String.valueOf(line.quantities().real())));
        table.getColumns().add(fixed(drawn("sort.fact.gap", ReceptionSortView::gap), NARROW));
        table.getColumns().add(numeric("sort.column.sorted", ReceptionLines::sortedOf));
        table.getColumns().add(fixed(drawn("manage.column.state", ReceptionSortView::state), MEDIUM));
        TableColumn<ReceptionLine, String> action = fixed(drawn("manage.nothing", this::sorter), MEDIUM);
        action.setText("");
        table.getColumns().add(action);
        return table;
    }

    private static Node brand(ReceptionLine line) {
        Label name = new Label(line.brand().name());
        name.getStyleClass().add("strong");
        Label source = new Label(ReceptionLines.sourceOf(line));
        source.getStyleClass().addAll("soft", "small");
        return new VBox(name, source);
    }

    private static Node gap(ReceptionLine line) {
        Label gap = new Label(ReceptionLines.gapOf(line));
        gap.getStyleClass().add(line.quantities().gap() == 0 ? "soft" : "message-bad");
        return gap;
    }

    private static Node state(ReceptionLine line) {
        Label state = new Label(ReceptionLines.stateOf(line));
        state.getStyleClass().addAll("pill", line.isSorted() ? "pill-ok" : "pill-warn");
        state.setMinWidth(Region.USE_PREF_SIZE);
        return state;
    }

    private Node sorter(ReceptionLine line) {
        Button sort = new Button(Texts.get(line.isSorted() ? "sort.review" : "sort.sort"));
        sort.getStyleClass().add("small");
        if (!line.isSorted()) {
            sort.getStyleClass().add("primary");
        }
        sort.setFocusTraversable(false);
        sort.setOnAction(event -> {
            sorting.start(new LineRef(model.receptionId(), line.id()), line);
            overlay.open(LineSortView.dialog(sorting, line, overlay::close));
        });
        return sort;
    }

    private static TableColumn<ReceptionLine, String> numeric(String key, Function<ReceptionLine, String> text) {
        TableColumn<ReceptionLine, String> column = fixed(text(key, text), NARROW);
        column.getStyleClass().add("numeric");
        return column;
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
