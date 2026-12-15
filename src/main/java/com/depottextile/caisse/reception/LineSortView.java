package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.api.ReceptionLine;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.ArticleFormView;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import java.util.stream.Collectors;
import javafx.beans.property.StringProperty;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public class LineSortView extends VBox {

    private static final double SPACING = 8;
    private static final double WIDTH = 760;
    private static final double ARTICLE_WIDTH = 150;
    private static final double SMALL_WIDTH = 64;
    private static final double PRICE_WIDTH = 84;
    private static final double COUNTED_WIDTH = 150;
    private static final PseudoClass LOSS = PseudoClass.getPseudoClass("loss");

    public LineSortView(LineSortViewModel model, ReceptionLine line) {
        super(SPACING);
        VBox rows = new VBox(SPACING);
        Runnable draw = () -> rows.getChildren().setAll(model.getRows().stream().map(row -> line(model, row))
                .collect(Collectors.toList()));
        model.getRows().addListener((ListChangeListener<SortRow>) change -> draw.run());
        draw.run();
        setPrefWidth(WIDTH);
        getChildren().addAll(
                FormView.text(Texts.get("sort.line.heading", line.brand().name(), ReceptionLines.sourceOf(line))),
                counting(model), headings(), rows, foot(model), FormView.soft("sort.line.hint"));
    }

    public static DialogView dialog(LineSortViewModel model, ReceptionLine line, Runnable close) {
        DialogView dialog = new DialogView("sort.line.title", new LineSortView(model, line))
                .cancel("dialog.cancel", close)
                .confirm("sort.line.save", model::save);
        dialog.setMaxWidth(WIDTH + WIDTH / SPACING);
        return dialog;
    }

    private static HBox counting(LineSortViewModel model) {
        TextField counted = new TextField();
        counted.textProperty().bindBidirectional(model.countedProperty());
        counted.setMaxWidth(COUNTED_WIDTH);
        Label gap = new Label();
        gap.getStyleClass().add("margin");
        gap.textProperty().bind(model.gapProperty());
        gap.pseudoClassStateChanged(LOSS, model.offProperty().get());
        model.offProperty().addListener((property, before, now) -> gap.pseudoClassStateChanged(LOSS, now));
        HBox counting = new HBox(SPACING + SPACING, ArticleFormView.chosen("sort.line.category",
                model.getCategories(), model.categoryProperty()), FormView.labelled("sort.line.counted", counted),
                gap);
        counting.setAlignment(Pos.BOTTOM_LEFT);
        return counting;
    }

    private static HBox foot(LineSortViewModel model) {
        Label left = new Label();
        left.getStyleClass().add("strong");
        left.textProperty().bind(model.leftProperty());
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox foot = new HBox(SPACING, small("manage.split.add-row", model::addRow),
                small("sort.line.rest", model::putTheRestOnTheLastRow), gap, left);
        foot.setAlignment(Pos.CENTER_LEFT);
        return foot;
    }

    private static Button small(String key, Runnable action) {
        Button button = new Button(Texts.get(key));
        button.getStyleClass().add("small");
        button.setFocusTraversable(false);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static HBox headings() {
        HBox headings = new HBox(SPACING, heading("sort.column.article", ARTICLE_WIDTH), grown("sort.column.name"),
                heading("manage.variant.size", SMALL_WIDTH), heading("manage.variant.colour", PRICE_WIDTH),
                heading("sort.column.purchase", PRICE_WIDTH), heading("sort.column.sale", PRICE_WIDTH),
                heading("manage.split.pieces", SMALL_WIDTH + SMALL_WIDTH / 2));
        headings.setAlignment(Pos.CENTER_LEFT);
        return headings;
    }

    private static Label heading(String key, double width) {
        Label heading = new Label(Texts.get(key));
        heading.getStyleClass().add("field-label");
        heading.setMinWidth(width);
        heading.setMaxWidth(width);
        return heading;
    }

    private static Label grown(String key) {
        Label heading = new Label(Texts.get(key));
        heading.getStyleClass().add("field-label");
        heading.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(heading, Priority.ALWAYS);
        return heading;
    }

    private static Node line(LineSortViewModel model, SortRow row) {
        TextField name = field(row.nameProperty(), 0);
        HBox.setHgrow(name, Priority.ALWAYS);
        TextField purchase = field(row.purchasePriceProperty(), PRICE_WIDTH);
        TextField sale = field(row.salePriceProperty(), PRICE_WIDTH);
        Runnable lock = () -> {
            name.setDisable(!row.isNew());
            purchase.setDisable(!row.isNew());
            sale.setDisable(!row.isNew());
        };
        row.articleProperty().addListener((property, before, now) -> lock.run());
        lock.run();
        Button remove = new Button(Texts.get("sale.line.remove"));
        remove.getStyleClass().addAll("icon", "danger");
        remove.setMinWidth(Region.USE_PREF_SIZE);
        remove.setFocusTraversable(false);
        remove.setOnAction(event -> model.remove(row));
        HBox line = new HBox(SPACING, article(model, row), name, field(row.sizeProperty(), SMALL_WIDTH),
                field(row.colourProperty(), PRICE_WIDTH), purchase, sale, field(row.quantityProperty(), SMALL_WIDTH),
                remove);
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }

    private static ComboBox<ProductSummary> article(LineSortViewModel model, SortRow row) {
        ComboBox<ProductSummary> article = new ComboBox<>(model.getArticles());
        article.setMinWidth(ARTICLE_WIDTH);
        article.setMaxWidth(ARTICLE_WIDTH);
        article.valueProperty().bindBidirectional(row.articleProperty());
        article.setConverter(new StringConverter<>() {
            @Override
            public String toString(ProductSummary product) {
                return product == null ? "" : product.name();
            }

            @Override
            public ProductSummary fromString(String text) {
                return null;
            }
        });
        return article;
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
