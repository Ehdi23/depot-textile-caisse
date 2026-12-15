package com.depottextile.caisse.scanner;

import com.depottextile.caisse.i18n.Texts;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

public class PhoneLinkView extends VBox {

    private static final double SPACING = 12;
    private static final int CODE_SIZE = 240;
    private static final int MARGIN_MODULES = 4;

    public PhoneLinkView(String link) {
        super(SPACING);
        Label steps = new Label(Texts.get("scanner.link.steps"));
        steps.setWrapText(true);
        getChildren().addAll(new QrCodeView(link, CODE_SIZE, MARGIN_MODULES), steps);
        setAlignment(Pos.CENTER);
    }
}
