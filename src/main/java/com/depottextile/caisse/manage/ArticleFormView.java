package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.ui.FormView;
import javafx.beans.property.Property;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public class ArticleFormView extends VBox {

    private static final double SPACING = 12;
    private static final int DESCRIPTION_ROWS = 2;
    private static final PseudoClass LOSS = PseudoClass.getPseudoClass("loss");

    private final TextField name = new TextField();

    public ArticleFormView(ArticleForm form, Node besideTheThreshold) {
        super(SPACING);
        name.textProperty().bindBidirectional(form.nameProperty());
        Label margin = new Label();
        margin.getStyleClass().add("margin");
        margin.textProperty().bind(form.marginProperty());
        margin.pseudoClassStateChanged(LOSS, form.lossProperty().get());
        form.lossProperty().addListener((property, before, now) -> margin.pseudoClassStateChanged(LOSS, now));
        TextArea description = new TextArea();
        description.setPrefRowCount(DESCRIPTION_ROWS);
        description.setWrapText(true);
        description.textProperty().bindBidirectional(form.descriptionProperty());
        getChildren().addAll(FormView.labelled("manage.new.name", name),
                pair(besideTheThreshold, typed("manage.article.threshold", form.alertThresholdProperty())),
                pair(chosen("manage.article.category", form.getCategories(), form.categoryProperty()),
                        chosen("manage.article.brand", form.getBrands(), form.brandProperty())),
                pair(typed("manage.article.purchase", form.purchasePriceProperty()),
                        typed("manage.article.sale", form.salePriceProperty())),
                FormView.labelled("manage.article.margin", margin),
                FormView.labelled("manage.new.description", description));
    }

    public void focusName() {
        name.requestFocus();
    }

    public static HBox pair(Node left, Node right) {
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        return new HBox(SPACING, left, right);
    }

    public static VBox typed(String key, StringProperty value) {
        TextField field = new TextField();
        field.textProperty().bindBidirectional(value);
        return FormView.labelled(key, field);
    }

    public static VBox chosen(String key, ObservableList<Named> names, Property<Named> value) {
        ComboBox<Named> choice = new ComboBox<>(names);
        choice.setMaxWidth(Double.MAX_VALUE);
        choice.valueProperty().bindBidirectional(value);
        choice.setConverter(new StringConverter<>() {
            @Override
            public String toString(Named named) {
                return named == null ? "" : named.name();
            }

            @Override
            public Named fromString(String text) {
                return null;
            }
        });
        return FormView.labelled(key, choice);
    }
}
