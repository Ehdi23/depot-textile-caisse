package com.depottextile.caisse.ui;

import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Shape;
import javafx.scene.shape.StrokeLineCap;

public class CheckView extends StackPane {

    private static final double RADIUS = 34;
    private static final double CIRCLE_LENGTH = 214;
    private static final double TICK_LENGTH = 46;
    private static final double[] TICK = {-15, 1, -5, 11, 15, -11};

    public CheckView() {
        Circle circle = new Circle(RADIUS);
        Polyline tick = new Polyline(TICK);
        tick.setStrokeLineCap(StrokeLineCap.ROUND);
        getChildren().addAll(drawn(circle, CIRCLE_LENGTH), drawn(tick, TICK_LENGTH));
    }

    private static Shape drawn(Shape shape, double length) {
        shape.getStyleClass().add("check");
        shape.getStrokeDashArray().setAll(length, length);
        shape.setStrokeDashOffset(length);
        AnimatedView.glide(shape.strokeDashOffsetProperty(), 0);
        return shape;
    }
}
