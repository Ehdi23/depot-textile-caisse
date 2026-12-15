package com.depottextile.caisse.manage;

import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public final class VariantDraft {

    private final String size;
    private final String colour;
    private final StringProperty barcode = new SimpleStringProperty("");
    private final StringProperty stock = new SimpleStringProperty("");

    VariantDraft(String size, String colour) {
        this.size = size;
        this.colour = colour;
    }

    public String size() {
        return size;
    }

    public String colour() {
        return colour;
    }

    public StringProperty barcodeProperty() {
        return barcode;
    }

    public StringProperty stockProperty() {
        return stock;
    }

    public String name() {
        return VariantRow.nameOf(size, colour);
    }

    public String code() {
        String typed = barcode.get().trim();
        return typed.isEmpty() ? null : typed;
    }
}
