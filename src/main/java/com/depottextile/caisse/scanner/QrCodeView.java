package com.depottextile.caisse.scanner;

import com.google.zxing.common.BitMatrix;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class QrCodeView extends Canvas {

    public QrCodeView(String text, int size, int marginModules) {
        BitMatrix code = QrCode.of(text);
        int module = Math.max(1, size / (code.getWidth() + 2 * marginModules));
        double side = module * (code.getWidth() + 2 * marginModules);
        setWidth(side);
        setHeight(side);
        GraphicsContext pen = getGraphicsContext2D();
        pen.setFill(Color.WHITE);
        pen.fillRect(0, 0, side, side);
        pen.setFill(Color.BLACK);
        for (int row = 0; row < code.getHeight(); row++) {
            for (int column = 0; column < code.getWidth(); column++) {
                if (code.get(column, row)) {
                    pen.fillRect((column + marginModules) * module, (row + marginModules) * module, module, module);
                }
            }
        }
    }
}
