package com.depottextile.caisse.reception;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.ShellView;
import java.util.stream.Collectors;
import javafx.beans.property.StringProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class InvoiceView extends VBox {

    private static final double SPACING = 6;
    private static final double NAME_WIDTH = 92;
    private static final double QUANTITY_WIDTH = 50;
    private static final double PRICE_WIDTH = 78;
    private static final PseudoClass DOUBT = PseudoClass.getPseudoClass("doubt");

    private final InvoiceViewModel model;

    public InvoiceView(InvoiceViewModel model, InvoiceFileViewModel file, ShellView shell) {
        super(SPACING);
        this.model = model;
        VBox rows = new VBox(SPACING);
        Runnable draw = () -> rows.getChildren().setAll(model.getRows().stream().map(this::line)
                .collect(Collectors.toList()));
        model.getRows().addListener((ListChangeListener<InvoiceRow>) change -> draw.run());
        draw.run();
        VBox sheet = new VBox(SPACING, headings(), rows, foot());
        sheet.getStyleClass().addAll("card", "facts");
        sheet.setMaxWidth(Double.MAX_VALUE);
        ScrollPane scroll = new ScrollPane(sheet);
        scroll.setFitToWidth(true);
        HBox.setHgrow(scroll, Priority.ALWAYS);
        HBox both = new HBox(SPACING, new InvoiceFileView(file, shell), scroll);
        VBox.setVgrow(both, Priority.ALWAYS);
        Label hint = FormView.soft("invoice.hint");
        hint.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(title(), hint, both);
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(model.noticeProperty());
    }

    private HBox title() {
        Button validate = new Button(Texts.get("invoice.validate"));
        validate.getStyleClass().add("primary");
        validate.setFocusTraversable(false);
        validate.disableProperty().bind(model.busyProperty());
        validate.setOnAction(event -> model.validate());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, FormView.title("invoice.title"), gap, validate);
        heading.setAlignment(Pos.CENTER_LEFT);
        return heading;
    }

    private HBox foot() {
        Button add = new Button(Texts.get("manage.split.add-row"));
        add.getStyleClass().add("small");
        add.setFocusTraversable(false);
        add.setOnAction(event -> model.addRow());
        Label summary = new Label();
        summary.getStyleClass().add("strong");
        summary.textProperty().bind(model.summaryProperty());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox foot = new HBox(SPACING, add, gap, summary);
        foot.setAlignment(Pos.CENTER_LEFT);
        return foot;
    }

    private static HBox headings() {
        Label label = heading("invoice.column.label", 0);
        HBox.setHgrow(label, Priority.ALWAYS);
        label.setMaxWidth(Double.MAX_VALUE);
        return new HBox(SPACING, label, heading("invoice.column.brand", NAME_WIDTH),
                heading("reception.column.category", NAME_WIDTH), heading("invoice.column.quantity", QUANTITY_WIDTH),
                heading("invoice.column.price", PRICE_WIDTH + PRICE_WIDTH));
    }

    private static Label heading(String key, double width) {
        Label heading = new Label(Texts.get(key));
        heading.getStyleClass().add("field-label");
        if (width > 0) {
            heading.setMinWidth(width);
            heading.setMaxWidth(width);
        }
        return heading;
    }

    private Node line(InvoiceRow row) {
        TextField label = field(row.labelProperty(), 0);
        HBox.setHgrow(label, Priority.ALWAYS);
        label.setMinWidth(QUANTITY_WIDTH);
        Button remove = new Button(Texts.get("sale.line.remove"));
        remove.getStyleClass().addAll("icon", "danger");
        remove.setMinWidth(Region.USE_PREF_SIZE);
        remove.setFocusTraversable(false);
        remove.setOnAction(event -> model.remove(row));
        HBox line = new HBox(SPACING, label, typedOrChosen(model.getBrands(), row.brandProperty()),
                typedOrChosen(model.getCategories(), row.categoryProperty()),
                field(row.quantityProperty(), QUANTITY_WIDTH), field(row.priceProperty(), PRICE_WIDTH), confirming(row),
                remove);
        line.setAlignment(Pos.CENTER_LEFT);
        line.pseudoClassStateChanged(DOUBT, row.doubtfulProperty().get());
        row.doubtfulProperty().addListener((property, before, now) -> line.pseudoClassStateChanged(DOUBT, now));
        line.getStyleClass().add("invoice-line");
        return line;
    }

    private Button confirming(InvoiceRow row) {
        Button confirm = new Button(Texts.get("invoice.row.confirm"));
        confirm.getStyleClass().add("small");
        confirm.setFocusTraversable(false);
        confirm.setMinWidth(Region.USE_PREF_SIZE);
        confirm.visibleProperty().bind(row.doubtfulProperty());
        confirm.managedProperty().bind(row.doubtfulProperty());
        confirm.setOnAction(event -> model.confirm(row));
        return confirm;
    }

    private static ComboBox<String> typedOrChosen(ObservableList<String> names, StringProperty value) {
        ComboBox<String> choice = new ComboBox<>(names);
        choice.setEditable(true);
        choice.setMinWidth(NAME_WIDTH);
        choice.setMaxWidth(NAME_WIDTH);
        choice.getEditor().textProperty().bindBidirectional(value);
        return choice;
    }

    private static TextField field(StringProperty value, double width) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(value);
        if (width > 0) {
            field.setMinWidth(width);
            field.setMaxWidth(width);
        }
        return field;
    }
}
