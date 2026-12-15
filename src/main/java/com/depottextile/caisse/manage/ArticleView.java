package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.StockMove;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.ArticleDialogsView.Chosen;
import com.depottextile.caisse.manage.ArticleRow.StockLevel;
import com.depottextile.caisse.money.Margin;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.OverlayView;
import com.depottextile.caisse.ui.ShellView;
import java.util.function.Function;
import java.util.function.Supplier;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class ArticleView extends VBox {

    private static final double SPACING = 12;
    private static final int FACTS_PER_ROW = 4;
    private static final double QUARTER = 25;
    private static final double NARROW = 90;
    private static final double MEDIUM = 130;
    private static final double ACTIONS = 170;
    private static final double MOVES_HEIGHT = 150;

    private final ArticleViewModel model;
    private final ArticleEditViewModel edit;
    private final OverlayView overlay;
    private final Button back = new Button(Texts.get("manage.article.back"));
    private final GridPane facts = new GridPane();
    private final Label name = FormView.title("manage.article.loading");
    private final Label state = new Label();

    public ArticleView(ArticleViewModel model, ArticleEditViewModel edit, ShellView shell) {
        super(SPACING);
        this.model = model;
        this.edit = edit;
        this.overlay = shell.overlay();
        back.getStyleClass().add("link");
        back.setFocusTraversable(false);
        facts.getStyleClass().addAll("card", "facts");
        for (int column = 0; column < FACTS_PER_ROW; column++) {
            ColumnConstraints quarter = new ColumnConstraints();
            quarter.setPercentWidth(QUARTER);
            facts.getColumnConstraints().add(quarter);
        }
        Node variants = variants();
        VBox.setVgrow(variants, Priority.ALWAYS);
        getChildren().addAll(back, heading(), facts, variantsHeading(), variants, movesTitle(), moves());
        edit.whenDone(this::changed);
        shell.toasts().refusalsOf(edit.messageProperty());
        shell.toasts().noticesOf(edit.noticeProperty());
        model.productProperty().addListener((property, before, now) -> show(now));
        model.totalProperty().addListener((property, before, now) -> show(model.productProperty().get()));
        show(model.productProperty().get());
        shell.toasts().refusalsOf(model.messageProperty());
    }

    private HBox heading() {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, name, state, gap,
                action("manage.edit", product -> ArticleDialogsView.edit(edit, product, overlay::close)));
        heading.setAlignment(Pos.CENTER_LEFT);
        return heading;
    }

    private HBox variantsHeading() {
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, section("manage.article.variants"), gap,
                action("manage.variant.add", product -> ArticleDialogsView.addVariant(edit, product, overlay::close)));
        heading.setAlignment(Pos.CENTER_LEFT);
        return heading;
    }

    private Button action(String key, Function<Product, Node> dialog) {
        Button action = new Button(Texts.get(key));
        action.getStyleClass().add("small");
        action.setFocusTraversable(false);
        action.disableProperty().bind(model.productProperty().isNull());
        action.setOnAction(event -> overlay.open(dialog.apply(model.productProperty().get())));
        return action;
    }

    private void changed() {
        overlay.close();
        model.open(model.productProperty().get().id());
    }

    public void onBack(Runnable action) {
        back.setOnAction(event -> action.run());
    }

    private void show(Product product) {
        facts.getChildren().clear();
        state.getStyleClass().setAll("label");
        state.setText("");
        if (product == null) {
            name.setText(Texts.get("manage.article.loading"));
            return;
        }
        name.setText(product.name());
        state.setText(Texts.get(product.active() ? "manage.state.active" : "manage.state.inactive"));
        state.getStyleClass().addAll("pill", product.active() ? "pill-ok" : "pill-off");
        Margin margin = Margin.between(product.purchasePrice(), product.salePrice());
        Label gained = new Label(margin.describe());
        gained.getStyleClass().addAll("fact", margin.isLoss() ? "message-bad" : "message-ok");
        facts.addRow(0, fact("manage.article.reference", product.reference()),
                fact("manage.article.category", nameOf(product.category())),
                fact("manage.article.brand", nameOf(product.brand())),
                fact("manage.article.threshold", String.valueOf(product.alertThreshold())));
        facts.addRow(1, fact("manage.article.purchase", Money.format(product.purchasePrice())),
                fact("manage.article.sale", Money.format(product.salePrice())),
                FormView.labelled("manage.article.margin", gained),
                fact("manage.article.total", model.totalProperty().get()));
    }

    private static String nameOf(Named named) {
        return named == null ? Texts.get("manage.nothing") : named.name();
    }

    private static VBox fact(String key, String value) {
        Label shown = new Label(value);
        shown.getStyleClass().add("fact");
        return FormView.labelled(key, shown);
    }

    private static Label section(String key) {
        Label section = new Label(Texts.get(key));
        section.getStyleClass().add("strong");
        return section;
    }

    private Label movesTitle() {
        Label title = new Label();
        title.getStyleClass().add("strong");
        title.textProperty().bind(Bindings.createStringBinding(() -> {
            VariantRow chosen = model.selectedProperty().get();
            return Texts.get("manage.article.moves", chosen == null ? Texts.get("manage.nothing") : chosen.name());
        }, model.selectedProperty()));
        return title;
    }

    private Node variants() {
        TableView<VariantRow> table = new TableView<>(model.getVariants());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label());
        table.getColumns().add(fixed(text("manage.variant.size", row -> orNothing(row.variant().size())), NARROW));
        table.getColumns().add(fixed(text("manage.variant.colour", row -> orNothing(row.variant().colour())),
                MEDIUM));
        table.getColumns().add(drawn("manage.variant.barcode", ArticleView::barcode));
        TableColumn<VariantRow, String> stock = fixed(drawn("manage.variant.stock", this::stock), MEDIUM);
        stock.getStyleClass().add("numeric");
        table.getColumns().add(stock);
        table.getColumns().add(fixed(drawn("manage.variant.state", row -> row.variant().active()
                ? pill("manage.variant.active", "pill-ok") : pill("manage.variant.stopped", "pill-off")), NARROW));
        table.getColumns().add(fixed(drawn("manage.nothing", this::actionsOn), ACTIONS));
        table.getColumns().get(table.getColumns().size() - 1).setText("");
        model.selectedProperty().addListener((property, before, now) -> table.getSelectionModel().select(now));
        table.getSelectionModel().selectedItemProperty().addListener((property, before, now) -> {
            if (now != null) {
                model.selectedProperty().set(now);
            }
        });
        return table;
    }

    private Node actionsOn(VariantRow row) {
        Product product = model.productProperty().get();
        HBox both = new HBox(SPACING / 2,
                small("manage.edit", () -> ArticleDialogsView.variant(edit, new Chosen(product, row), overlay::close)),
                small("manage.stock.correct", () -> ArticleDialogsView.correct(edit, row, overlay::close)));
        both.setAlignment(Pos.CENTER_RIGHT);
        return both;
    }

    private Button small(String key, Supplier<Node> dialog) {
        Button button = new Button(Texts.get(key));
        button.getStyleClass().add("small");
        button.setFocusTraversable(false);
        button.setOnAction(event -> overlay.open(dialog.get()));
        return button;
    }

    private static Node barcode(VariantRow row) {
        if (row.variant().barcode() == null) {
            return pill("manage.variant.no-barcode", "pill-warn");
        }
        Label code = new Label(row.variant().barcode());
        code.getStyleClass().add("mono");
        return code;
    }

    private Node stock(VariantRow row) {
        HBox both = new HBox(SPACING / 2, new Label(String.valueOf(row.quantity())));
        both.setAlignment(Pos.CENTER_RIGHT);
        Product product = model.productProperty().get();
        StockLevel level = product == null ? StockLevel.UNKNOWN : row.level(product.alertThreshold());
        if (level == StockLevel.LOW) {
            both.getChildren().add(pill("manage.stock.low", "pill-warn"));
        } else if (level == StockLevel.OUT) {
            both.getChildren().add(pill("manage.stock.out", "pill-bad"));
        }
        return both;
    }

    private Node moves() {
        TableView<StockMove> table = new TableView<>(model.getMoves());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(FormView.soft("manage.article.moves.none"));
        table.setFocusTraversable(false);
        table.setMinHeight(MOVES_HEIGHT);
        table.setPrefHeight(MOVES_HEIGHT);
        table.setMaxHeight(MOVES_HEIGHT);
        table.getColumns().add(fixed(text("manage.move.when", ArticleViewModel::when), MEDIUM));
        table.getColumns().add(fixed(text("manage.move.kind", ArticleViewModel::kind), MEDIUM));
        table.getColumns().add(numeric(text("manage.move.quantity", ArticleViewModel::signed)));
        table.getColumns().add(numeric(text("manage.move.after", move -> String.valueOf(move.quantityAfter()))));
        table.getColumns().add(text("manage.move.reason", move -> orNothing(move.reason())));
        return table;
    }

    private static String orNothing(String text) {
        return text == null ? Texts.get("manage.nothing") : text;
    }

    private static <T> TableColumn<T, String> numeric(TableColumn<T, String> column) {
        column.getStyleClass().add("numeric");
        return fixed(column, NARROW);
    }

    private static <T> TableColumn<T, String> text(String key, Function<T, String> text) {
        TableColumn<T, String> column = new TableColumn<>(Texts.get(key));
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    private static <T> TableColumn<T, String> fixed(TableColumn<T, String> column, double width) {
        column.setMinWidth(width);
        column.setMaxWidth(width);
        return column;
    }

    private static TableColumn<VariantRow, String> drawn(String key, Function<VariantRow, Node> drawing) {
        TableColumn<VariantRow, String> column = text(key, row -> "");
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                VariantRow row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(row == null ? null : drawing.apply(row));
            }
        });
        return column;
    }

    private static Label pill(String key, String kind) {
        Label pill = new Label(Texts.get(key));
        pill.getStyleClass().addAll("pill", kind);
        pill.setMinWidth(Region.USE_PREF_SIZE);
        return pill;
    }
}
