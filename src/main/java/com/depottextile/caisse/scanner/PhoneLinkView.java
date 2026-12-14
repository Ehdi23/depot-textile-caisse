package com.depottextile.caisse.scanner;

import com.depottextile.caisse.i18n.Texts;
import com.google.zxing.common.BitMatrix;
import java.util.function.Supplier;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;

public class PhoneLinkView extends VBox {

    private static final double SPACING = 12;
    private static final int CODE_SIZE = 280;
    private static final int MARGIN_MODULES = 4;

    public PhoneLinkView(String link) {
        super(SPACING);
        Label steps = new Label(Texts.get("scanner.link.steps"));
        steps.setWrapText(true);
        getChildren().addAll(draw(QrCode.of(link)), steps);
        setAlignment(Pos.CENTER);
        setPadding(new Insets(SPACING));
    }

    public static Node opener(Supplier<String> link) {
        Button open = new Button(Texts.get("scanner.link.open"));
        open.setOnAction(event -> {
            Stage window = new Stage();
            window.setTitle(Texts.get("scanner.link.title"));
            window.setScene(new Scene(new PhoneLinkView(link.get())));
            window.show();
        });
        HBox bar = new HBox(open);
        bar.setAlignment(Pos.CENTER_RIGHT);
        return bar;
    }

    private static Canvas draw(BitMatrix code) {
        int module = CODE_SIZE / (code.getWidth() + 2 * MARGIN_MODULES);
        double side = module * (code.getWidth() + 2 * MARGIN_MODULES);
        Canvas canvas = new Canvas(side, side);
        GraphicsContext pen = canvas.getGraphicsContext2D();
        pen.setFill(Color.WHITE);
        pen.fillRect(0, 0, side, side);
        pen.setFill(Color.BLACK);
        for (int row = 0; row < code.getHeight(); row++) {
            for (int column = 0; column < code.getWidth(); column++) {
                if (code.get(column, row)) {
                    pen.fillRect((column + MARGIN_MODULES) * module, (row + MARGIN_MODULES) * module, module, module);
                }
            }
        }
        return canvas;
    }
}
