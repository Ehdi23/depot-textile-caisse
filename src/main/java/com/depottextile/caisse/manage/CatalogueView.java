package com.depottextile.caisse.manage;

import com.depottextile.caisse.ui.AnimatedView;
import com.depottextile.caisse.ui.ShellView;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.scene.layout.StackPane;

public class CatalogueView extends StackPane {

    private final ArticlesView list;
    private final ArticleView sheet;

    public CatalogueView(ArticlesViewModel articles, ArticleSheet opened, ShellView shell) {
        ArticleViewModel article = opened.article();
        list = new ArticlesView(articles, shell);
        sheet = new ArticleView(article, opened.edit(), shell);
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

    public void offerCreation(Supplier<NewArticleViewModel> drafts, ShellView shell, Consumer<UUID> created) {
        list.onCreate(() -> create(drafts.get(), shell, created));
    }

    private void create(NewArticleViewModel draft, ShellView shell, Consumer<UUID> created) {
        NewArticleView form = new NewArticleView(draft, shell);
        form.onCancel(() -> AnimatedView.show(this, list));
        draft.whenCreated(productId -> {
            created.accept(productId);
            AnimatedView.show(this, sheet);
        });
        draft.load();
        AnimatedView.show(this, form);
        form.focusName();
    }
}
