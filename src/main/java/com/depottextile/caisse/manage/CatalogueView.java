package com.depottextile.caisse.manage;

import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.ShellView;
import javafx.scene.layout.StackPane;

public class CatalogueView extends StackPane {

    public CatalogueView(ArticlesViewModel articles, ArticleViewModel article, ShellView shell) {
        ArticlesView list = new ArticlesView(articles, shell);
        ArticleView sheet = new ArticleView(article, shell);
        list.onOpen(productId -> {
            article.open(productId);
            AnimatedView.show(this, sheet);
        });
        sheet.onBack(() -> {
            articles.load();
            AnimatedView.show(this, list);
        });
        getChildren().add(list);
    }
}
