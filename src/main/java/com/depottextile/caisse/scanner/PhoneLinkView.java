package com.depottextile.caisse.scanner;

import com.depottextile.caisse.i18n.Texts;
import com.google.zxing.common.BitMatrix;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

public class PhoneLinkView extends VBox {

    private static final double SPACING = 12;
    private static final int CODE_SIZE = 240;
    private static final int MARGIN_MODULES = 4;

    public PhoneLinkView(String link) {
        super(SPACING);
        Label steps = new Label(Texts.get("scanner.link.steps"));
        steps.setWrapText(true);
        getChildren().addAll(draw(QrCode.of(link)), steps);
        setAlignment(Pos.CENTER);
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
