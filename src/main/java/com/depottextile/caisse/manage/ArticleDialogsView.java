package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.NewVariant;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.Variant;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import javafx.collections.FXCollections;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public final class ArticleDialogsView extends VBox {

    private static final double SPACING = 6;
    private static final double WIDE = 460;

    private ArticleDialogsView() {
    }

    public static DialogView edit(ArticleEditViewModel model, Product product, Runnable close) {
        model.edit(product);
        ComboBox<Boolean> state = states("manage.state.active", "manage.state.inactive");
        state.valueProperty().bindBidirectional(model.activeProperty());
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

    public record Chosen(Product product, VariantRow row) {
    }

    public static DialogView variant(ArticleEditViewModel model, Chosen chosen, Runnable close) {
        VariantRow row = chosen.row();
        Variant known = row.variant();
        TextField barcode = new TextField(known.barcode());
        ComboBox<Boolean> state = states("manage.variant.active", "manage.variant.stopped");
        state.setValue(known.active());
        TextField size = new TextField(known.size());
        TextField colour = new TextField(known.colour());
        return new DialogView("manage.variant.edit.title",
                FormView.text(Texts.get("manage.stock.known", row.name(), row.quantity())),
                ArticleFormView.pair(FormView.labelled("manage.variant.size", size),
                        FormView.labelled("manage.variant.colour", colour)),
                FormView.labelled("manage.variant.barcode", withDraw(barcode)),
                FormView.labelled("manage.edit.state", state), FormView.soft("manage.variant.edit.hint"))
                .cancel("dialog.cancel", close)
                .confirm("dialog.save", () -> model.changeVariant(chosen.product(), new Variant(known.id(), known.sku(),
                        size.getText(), colour.getText(), barcode.getText(), state.getValue())));
    }

    private static HBox withDraw(TextField barcode) {
        Button draw = new Button(Texts.get("manage.variant.draw-code"));
        draw.setFocusTraversable(false);
        draw.setOnAction(event -> barcode.setText(HouseBarcode.drawn()));
        HBox.setHgrow(barcode, Priority.ALWAYS);
        return new HBox(SPACING, barcode, draw);
    }

    private static ComboBox<Boolean> states(String onKey, String offKey) {
        ComboBox<Boolean> state = new ComboBox<>(FXCollections.observableArrayList(true, false));
        state.setMaxWidth(Double.MAX_VALUE);
        state.setConverter(new StringConverter<>() {
            @Override
            public String toString(Boolean on) {
                return Texts.get(Boolean.TRUE.equals(on) ? onKey : offKey);
            }

            @Override
            public Boolean fromString(String text) {
                return null;
            }
        });
        return state;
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
