package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.ArticleRow.StockLevel;
import com.depottextile.caisse.money.Money;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.ShellView;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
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
import javafx.util.StringConverter;

public class ArticlesView extends VBox {

    private static final double SPACING = 12;
    private static final double REFERENCE_WIDTH = 96;
    private static final double CATEGORY_WIDTH = 130;
    private static final double AMOUNT_WIDTH = 120;
    private static final double STATE_WIDTH = 96;
    private static final double FILTER_WIDTH = 180;
    private static final double DIMMED = 0.55;

    private Consumer<UUID> open = productId -> { };
    private final Button create = new Button(Texts.get("manage.articles.new"));

    public ArticlesView(ArticlesViewModel model, ShellView shell) {
        super(SPACING);
        Label hint = FormView.message("soft");
        hint.textProperty().bind(model.hintProperty());
        Node table = table(model);
        VBox.setVgrow(table, Priority.ALWAYS);
        create.getStyleClass().add("primary");
        create.setFocusTraversable(false);
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox heading = new HBox(SPACING, FormView.title("manage.articles"), gap, create);
        heading.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(heading, filters(model), table, hint);
        shell.toasts().refusalsOf(model.messageProperty());
    }

    public void onOpen(Consumer<UUID> action) {
        open = action;
    }

    public void onCreate(Runnable action) {
        create.setOnAction(event -> action.run());
    }

    private static HBox filters(ArticlesViewModel model) {
        TextField search = new TextField();
        search.setPromptText(Texts.get("manage.articles.search"));
        search.textProperty().bindBidirectional(model.searchProperty());
        HBox.setHgrow(search, Priority.ALWAYS);
        ComboBox<Named> category = new ComboBox<>(model.getCategories());
        category.setConverter(namesOnly());
        category.valueProperty().bindBidirectional(model.categoryProperty());
        category.setPrefWidth(FILTER_WIDTH);
        CheckBox inactive = new CheckBox(Texts.get("manage.articles.inactive"));
        inactive.selectedProperty().bindBidirectional(model.withInactiveProperty());
        inactive.setMinWidth(Region.USE_PREF_SIZE);
        HBox filters = new HBox(SPACING, search, category, inactive);
        filters.setAlignment(Pos.CENTER_LEFT);
        return filters;
    }

    private static StringConverter<Named> namesOnly() {
        return new StringConverter<>() {
            @Override
            public String toString(Named named) {
                return named == null ? "" : named.name();
            }

            @Override
            public Named fromString(String name) {
                return null;
            }
        };
    }

    private Node table(ArticlesViewModel model) {
        TableView<ArticleRow> table = new TableView<>(model.getArticles());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(FormView.soft("manage.articles.none"));
        table.setFocusTraversable(false);
        table.setRowFactory(view -> opening());
        table.getColumns().add(fixed(column("manage.column.reference", row -> row.product().reference()),
                REFERENCE_WIDTH));
        table.getColumns().add(article());
        table.getColumns().add(fixed(column("manage.column.category", ArticlesView::categoryOf), CATEGORY_WIDTH));
        TableColumn<ArticleRow, String> price = fixed(column("manage.column.price",
                row -> Money.format(row.product().salePrice())), AMOUNT_WIDTH);
        price.getStyleClass().add("numeric");
        table.getColumns().add(price);
        table.getColumns().add(stock());
        table.getColumns().add(state());
        return table;
    }

    private TableRow<ArticleRow> opening() {
        TableRow<ArticleRow> row = new TableRow<>();
        row.getStyleClass().add("clickable");
        row.setOnMouseClicked(click -> {
            if (!row.isEmpty()) {
                open.accept(row.getItem().product().id());
            }
        });
        return row;
    }

    private static String categoryOf(ArticleRow row) {
        String name = row.product().categoryName();
        return name == null ? Texts.get("manage.nothing") : name;
    }

    private static TableColumn<ArticleRow, String> column(String key, Function<ArticleRow, String> text) {
        TableColumn<ArticleRow, String> column = new TableColumn<>(Texts.get(key));
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        column.setSortable(false);
        column.setReorderable(false);
        return column;
    }

    private static TableColumn<ArticleRow, String> fixed(TableColumn<ArticleRow, String> column, double width) {
        column.setMinWidth(width);
        column.setMaxWidth(width);
        return column;
    }

    private static TableColumn<ArticleRow, String> drawn(String key, Function<ArticleRow, Node> drawing) {
        TableColumn<ArticleRow, String> column = column(key, row -> "");
        column.setCellFactory(view -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                ArticleRow row = empty || getTableRow() == null ? null : getTableRow().getItem();
                setGraphic(row == null ? null : drawing.apply(row));
            }
        });
        return column;
    }

    private static TableColumn<ArticleRow, String> article() {
        return drawn("manage.column.article", row -> {
            Label name = new Label(row.product().name());
            name.getStyleClass().add("strong");
            Label detail = new Label(ArticlesViewModel.describe(row.product()));
            detail.getStyleClass().addAll("soft", "small");
            VBox both = new VBox(name, detail);
            both.setOpacity(row.product().active() ? 1 : DIMMED);
            return both;
        });
    }

    private static TableColumn<ArticleRow, String> stock() {
        TableColumn<ArticleRow, String> column = fixed(drawn("manage.column.stock", row -> {
            HBox both = new HBox(SPACING / 2, new Label(row.quantity()));
            both.setAlignment(Pos.CENTER_RIGHT);
            if (row.level() == StockLevel.LOW) {
                both.getChildren().add(pill("manage.stock.low", "pill-warn"));
            } else if (row.level() == StockLevel.OUT) {
                both.getChildren().add(pill("manage.stock.out", "pill-bad"));
            }
            return both;
        }), AMOUNT_WIDTH);
        column.getStyleClass().add("numeric");
        return column;
    }

    private static TableColumn<ArticleRow, String> state() {
        return fixed(drawn("manage.column.state", row -> row.product().active()
                ? pill("manage.state.active", "pill-ok") : pill("manage.state.inactive", "pill-off")), STATE_WIDTH);
    }

    private static Label pill(String key, String kind) {
        Label pill = new Label(Texts.get(key));
        pill.getStyleClass().addAll("pill", kind);
        pill.setMinWidth(Region.USE_PREF_SIZE);
        return pill;
    }
}
