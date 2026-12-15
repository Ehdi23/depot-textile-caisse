package com.depottextile.caisse.manage;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.ShellView;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.StringProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class NewArticleView extends VBox {

    private static final double SPACING = 12;
    private static final double FORM_WIDTH = 320;
    private static final double NAME_WIDTH = 120;
    private static final double STOCK_WIDTH = 90;
    private static final double BUTTON_WIDTH = 76;

    private final NewArticleViewModel model;
    private final Button cancel = new Button(Texts.get("dialog.cancel"));
    private final ArticleFormView fields;

    public NewArticleView(NewArticleViewModel model, ShellView shell) {
        super(SPACING);
        this.model = model;
        this.fields = new ArticleFormView(model.form(),
                ArticleFormView.typed("manage.article.reference", model.referenceProperty()));
        Button create = new Button(Texts.get("manage.new.create"));
        create.getStyleClass().add("primary");
        create.disableProperty().bind(model.busyProperty());
        create.setOnAction(event -> model.create());
        cancel.setFocusTraversable(false);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, FormView.title("manage.new.title"), gap, cancel, create);
        heading.setAlignment(Pos.CENTER_LEFT);
        VBox right = new VBox(SPACING, values(), variants());
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox body = new HBox(SPACING, sheet(), right);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().addAll(heading, body);
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(model.noticeProperty());
    }

    public void onCancel(Runnable action) {
        cancel.setOnAction(event -> action.run());
    }

    public void focusName() {
        fields.focusName();
    }

    private Node sheet() {
        fields.getStyleClass().addAll("card", "form");
        fields.setMinWidth(FORM_WIDTH);
        fields.setMaxWidth(FORM_WIDTH);
        return fields;
    }

    private Node values() {
        VariantDrafts drafts = model.drafts();
        Node sizes = FormView.labelled("manage.new.sizes",
                tags(drafts.getSizes(), drafts::addSize, drafts::removeSize));
        Node colours = FormView.labelled("manage.new.colours",
                tags(drafts.getColours(), drafts::addColour, drafts::removeColour));
        HBox both = ArticleFormView.pair(sizes, colours);
        both.getStyleClass().addAll("card", "form");
        return both;
    }

    private static Node tags(ObservableList<String> values, Function<String, Boolean> add, Consumer<String> remove) {
        FlowPane shown = new FlowPane(SPACING / 2, SPACING / 2);
        TextField typed = new TextField();
        typed.setPromptText(Texts.get("manage.new.type-then-enter"));
        typed.setOnAction(event -> {
            add.apply(typed.getText());
            typed.clear();
        });
        Runnable draw = () -> shown.getChildren().setAll(values.stream().map(value -> tag(value, remove))
                .toArray(Node[]::new));
        values.addListener((ListChangeListener<String>) change -> draw.run());
        draw.run();
        return new VBox(SPACING / 2, typed, shown);
    }

    private static Button tag(String value, Consumer<String> remove) {
        Button tag = new Button(Texts.get("manage.new.tag", value));
        tag.getStyleClass().add("tag");
        tag.setFocusTraversable(false);
        tag.setOnAction(event -> remove.accept(value));
        return tag;
    }

    private Node variants() {
        TableView<VariantDraft> table = new TableView<>(model.drafts().getRows());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label());
        table.setFocusTraversable(false);
        TableColumn<VariantDraft, String> named = column("manage.new.variant");
        named.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().name()));
        named.setMinWidth(NAME_WIDTH);
        named.setMaxWidth(NAME_WIDTH);
        table.getColumns().add(named);
        table.getColumns().add(drawn("manage.variant.barcode", NewArticleView::field, VariantDraft::barcodeProperty));
        TableColumn<VariantDraft, String> stock = drawn("manage.new.stock", NewArticleView::field,
                VariantDraft::stockProperty);
        stock.setMinWidth(STOCK_WIDTH);
        stock.setMaxWidth(STOCK_WIDTH);
        table.getColumns().add(stock);
        VBox.setVgrow(table, Priority.ALWAYS);
        VBox all = new VBox(SPACING / 2, new HBox(fillCodes()), table);
        VBox.setVgrow(all, Priority.ALWAYS);
        return all;
    }

    private Button fillCodes() {
        Button fill = new Button(Texts.get("manage.new.fill-codes"));
        fill.getStyleClass().add("small");
        fill.setFocusTraversable(false);
        fill.setMinWidth(BUTTON_WIDTH);
        fill.setOnAction(event -> model.fillMissingCodes());
        return fill;
    }

    private static TextField field(StringProperty value) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(value);
        return field;
    }

    private static TableColumn<VariantDraft, String> column(String key) {
        TableColumn<VariantDraft, String> column = new TableColumn<>(Texts.get(key));
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    private static TableColumn<VariantDraft, String> drawn(String key, Function<StringProperty, Node> drawing,
            Function<VariantDraft, StringProperty> value) {
        TableColumn<VariantDraft, String> column = column(key);
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                VariantDraft row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(row == null ? null : drawing.apply(value.apply(row)));
            }
        });
        return column;
    }
}
