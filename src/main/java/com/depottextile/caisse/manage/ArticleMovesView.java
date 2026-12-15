package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.StockMove;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

public class ArticleMovesView extends VBox {

    private static final double SPACING = 12;
    private static final double NARROW = 90;
    private static final double MEDIUM = 130;
    private static final double HEIGHT = 150;

    public ArticleMovesView(ArticleViewModel model) {
        super(SPACING);
        Label title = new Label();
        title.getStyleClass().add("strong");
        title.textProperty().bind(Bindings.createStringBinding(() -> {
            VariantRow chosen = model.selectedProperty().get();
            return Texts.get("manage.article.moves", chosen == null ? Texts.get("manage.nothing") : chosen.name());
        }, model.selectedProperty()));
        TableView<StockMove> table = new TableView<>(model.getMoves());
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(FormView.soft("manage.article.moves.none"));
        table.setFocusTraversable(false);
        table.setMinHeight(HEIGHT);
        table.setPrefHeight(HEIGHT);
        table.setMaxHeight(HEIGHT);
        table.getColumns().add(ArticleView.fixed(ArticleView.text("manage.move.when", ArticleViewModel::when), MEDIUM));
        table.getColumns().add(ArticleView.fixed(ArticleView.text("manage.move.kind", ArticleViewModel::kind), MEDIUM));
        table.getColumns().add(numeric(ArticleView.text("manage.move.quantity", ArticleViewModel::signed)));
        table.getColumns().add(numeric(ArticleView.text("manage.move.after",
                move -> String.valueOf(move.quantityAfter()))));
        table.getColumns().add(ArticleView.text("manage.move.reason", move -> ArticleView.orNothing(move.reason())));
        getChildren().addAll(title, table);
    }

    private static TableColumn<StockMove, String> numeric(TableColumn<StockMove, String> column) {
        column.getStyleClass().add("numeric");
        return ArticleView.fixed(column, NARROW);
    }
}
