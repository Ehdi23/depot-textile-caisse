package com.depottextile.caisse.manage;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.DialogView;
import com.depottextile.caisse.ui.FormView;
import java.util.stream.Collectors;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

public class SplitView extends VBox {

    private static final double SPACING = 8;
    private static final double WIDTH = 460;
    private static final double QUANTITY_WIDTH = 84;
    private static final PseudoClass LOSS = PseudoClass.getPseudoClass("loss");

    public SplitView(SplitViewModel model, VariantRow lot) {
        super(SPACING);
        model.start(lot);
        VBox rows = new VBox(SPACING);
        Runnable draw = () -> rows.getChildren().setAll(model.getRows().stream().map(row -> line(model, row))
                .collect(Collectors.toList()));
        model.getRows().addListener((ListChangeListener<SplitRow>) change -> draw.run());
        draw.run();
        Button add = new Button(Texts.get("manage.split.add-row"));
        add.getStyleClass().add("small");
        add.setFocusTraversable(false);
        add.setOnAction(event -> model.addRow());
        Label left = new Label();
        left.getStyleClass().add("margin");
        left.textProperty().bind(model.leftProperty());
        model.tooManyProperty().addListener((property, before, now) -> left.pseudoClassStateChanged(LOSS, now));
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox foot = new HBox(SPACING, add, gap, left);
        foot.setAlignment(Pos.CENTER_LEFT);
        setPrefWidth(WIDTH);
        getChildren().addAll(FormView.text(Texts.get("manage.stock.known", lot.name(), lot.quantity())),
                headings(), rows, foot, FormView.soft("manage.split.hint"));
    }

    public static DialogView dialog(SplitViewModel model, VariantRow lot, Runnable close) {
        DialogView dialog = new DialogView("manage.split.title", new SplitView(model, lot))
                .cancel("dialog.cancel", close)
                .confirm("manage.split", model::split);
        dialog.setMaxWidth(WIDTH + WIDTH / 2);
        return dialog;
    }

    private static HBox headings() {
        Label size = heading("manage.variant.size");
        Label colour = heading("manage.variant.colour");
        Label pieces = heading("manage.split.pieces");
        pieces.setMinWidth(QUANTITY_WIDTH + QUANTITY_WIDTH / 2);
        HBox.setHgrow(size, Priority.ALWAYS);
        HBox.setHgrow(colour, Priority.ALWAYS);
        return new HBox(SPACING, size, colour, pieces);
    }

    private static Label heading(String key) {
        Label heading = new Label(Texts.get(key));
        heading.getStyleClass().add("field-label");
        heading.setMaxWidth(Double.MAX_VALUE);
        return heading;
    }

    private static Node line(SplitViewModel model, SplitRow row) {
        TextField size = new TextField();
        size.textProperty().bindBidirectional(row.sizeProperty());
        TextField colour = new TextField();
        colour.textProperty().bindBidirectional(row.colourProperty());
        TextField quantity = new TextField();
        quantity.textProperty().bindBidirectional(row.quantityProperty());
        quantity.setMinWidth(QUANTITY_WIDTH);
        quantity.setMaxWidth(QUANTITY_WIDTH);
        Button remove = new Button(Texts.get("sale.line.remove"));
        remove.getStyleClass().addAll("icon", "danger");
        remove.setFocusTraversable(false);
        remove.setOnAction(event -> model.remove(row));
        HBox.setHgrow(size, Priority.ALWAYS);
        HBox.setHgrow(colour, Priority.ALWAYS);
        HBox line = new HBox(SPACING, size, colour, quantity, remove);
        line.setAlignment(Pos.CENTER_LEFT);
        return line;
    }
}
