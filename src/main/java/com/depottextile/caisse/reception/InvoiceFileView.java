package com.depottextile.caisse.reception;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.ui.FormView;
import com.depottextile.caisse.ui.ShellView;
import java.io.ByteArrayInputStream;
import java.io.File;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

public class InvoiceFileView extends VBox {

    private static final double SPACING = 8;
    private static final double WIDTH = 230;
    private static final double MARGIN = 18;
    private static final double ENLARGED = 3;

    private final InvoiceFileViewModel model;
    private final ImageView page = new ImageView();

    public InvoiceFileView(InvoiceFileViewModel model, ShellView shell) {
        super(SPACING);
        this.model = model;
        getStyleClass().addAll("card", "facts");
        setMinWidth(WIDTH);
        setMaxWidth(WIDTH);
        Button drop = new Button(Texts.get("invoice.file.drop"));
        drop.setMaxWidth(Double.MAX_VALUE);
        drop.setFocusTraversable(false);
        drop.disableProperty().bind(model.busyProperty());
        drop.setOnAction(event -> choose());
        ScrollPane scroll = new ScrollPane(original());
        VBox.setVgrow(scroll, Priority.ALWAYS);
        Label hint = FormView.soft("invoice.file.hint");
        hint.setMinHeight(Region.USE_PREF_SIZE);
        getChildren().addAll(drop, hint, turning(), scroll);
        shell.toasts().refusalsOf(model.messageProperty());
        shell.toasts().noticesOf(model.noticeProperty());
    }

    private ImageView original() {
        page.setPreserveRatio(true);
        page.setFitWidth(WIDTH - 2 * MARGIN);
        page.getStyleClass().add("clickable");
        page.setOnMouseClicked(click -> page.setFitWidth(page.getFitWidth() > WIDTH ? WIDTH - 2 * MARGIN
                : ENLARGED * WIDTH));
        model.pictureProperty().addListener((property, before, now) -> draw(now));
        draw(model.pictureProperty().get());
        return page;
    }

    private HBox turning() {
        Label place = new Label();
        place.getStyleClass().add("soft");
        place.textProperty().bind(model.placeProperty());
        Region left = new Region();
        Region right = new Region();
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        HBox turning = new HBox(SPACING, turn("invoice.file.previous", model::previousPage), left, place, right,
                turn("invoice.file.next", model::nextPage));
        turning.setAlignment(Pos.CENTER);
        turning.visibleProperty().bind(model.pagesProperty().greaterThan(0));
        turning.managedProperty().bind(turning.visibleProperty());
        return turning;
    }

    private static Button turn(String key, Runnable action) {
        Button turn = new Button(Texts.get(key));
        turn.getStyleClass().add("small");
        turn.setFocusTraversable(false);
        turn.setOnAction(event -> action.run());
        return turn;
    }

    private void draw(byte[] picture) {
        page.setImage(picture == null ? null : new Image(new ByteArrayInputStream(picture)));
    }

    private void choose() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(Texts.get("invoice.file.drop"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(Texts.get("invoice.file.kinds"), "*.pdf",
                "*.jpg", "*.jpeg", "*.png"));
        File chosen = chooser.showOpenDialog(getScene().getWindow());
        if (chosen != null) {
            model.drop(chosen.toPath());
        }
    }
}
