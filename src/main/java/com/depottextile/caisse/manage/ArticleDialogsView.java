package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.NewVariant;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public final class ArticleDialogsView extends VBox {

    private static final double SPACING = 6;
    private static final double WIDE = 460;

    private ArticleDialogsView() {
    }

    public static DialogView edit(ArticleEditViewModel model, Product product, Runnable close) {
        model.edit(product);
        ComboBox<Boolean> state = new ComboBox<>(FXCollections.observableArrayList(true, false));
        state.setMaxWidth(Double.MAX_VALUE);
        state.valueProperty().bindBidirectional(model.activeProperty());
        state.setConverter(new StringConverter<>() {
            @Override
            public String toString(Boolean active) {
                return Texts.get(Boolean.TRUE.equals(active) ? "manage.state.active" : "manage.state.inactive");
            }

            @Override
            public Boolean fromString(String text) {
                return null;
            }
        });
        ArticleFormView form = new ArticleFormView(model.form(), FormView.labelled("manage.edit.state", state));
        DialogView dialog = new DialogView("manage.edit.title", form, FormView.soft("manage.edit.hint"))
                .cancel("dialog.cancel", close)
                .confirm("dialog.save", () -> model.save(product));
        dialog.setMaxWidth(WIDE);
        return dialog;
    }

    public static DialogView addVariant(ArticleEditViewModel model, Product product, Runnable close) {
        TextField size = new TextField();
        TextField colour = new TextField();
        TextField barcode = new TextField();
        return new DialogView("manage.variant.add.title",
                ArticleFormView.pair(FormView.labelled("manage.variant.size", size),
                        FormView.labelled("manage.variant.colour", colour)),
                FormView.labelled("manage.variant.barcode", barcode))
                .cancel("dialog.cancel", close)
                .confirm("dialog.save", () -> model.addVariant(product,
                        new NewVariant(size.getText(), colour.getText(), barcode.getText())));
    }

    public static DialogView correct(ArticleEditViewModel model, VariantRow row, Runnable close) {
        TextField counted = new TextField();
        TextField reason = new TextField();
        return new DialogView("manage.stock.title",
                FormView.text(Texts.get("manage.stock.known", row.name(), row.quantity())),
                FormView.labelled("manage.stock.counted", counted),
                FormView.labelled("manage.stock.reason", new VBox(SPACING, reason, usualReasons(reason))),
                FormView.soft("manage.stock.hint"))
                .cancel("dialog.cancel", close)
                .confirm("dialog.save", () -> model.correct(row, counted.getText(), reason.getText()));
    }

    private static Node usualReasons(TextField reason) {
        FlowPane reasons = new FlowPane(SPACING, SPACING);
        for (String usual : Texts.get("manage.stock.reasons").split(",")) {
            Button quick = new Button(usual);
            quick.getStyleClass().add("tag");
            quick.setFocusTraversable(false);
            quick.setOnAction(event -> reason.setText(usual));
            reasons.getChildren().add(quick);
        }
        return reasons;
    }
}
