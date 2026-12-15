package com.depottextile.caisse.manage;

import java.util.OptionalInt;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public final class SplitRow {

    private final StringProperty size = new SimpleStringProperty("");
    private final StringProperty colour = new SimpleStringProperty("");
    private final StringProperty quantity = new SimpleStringProperty("");

    public StringProperty sizeProperty() {
        return size;
    }

    public StringProperty colourProperty() {
        return colour;
    }

    public StringProperty quantityProperty() {
        return quantity;
    }

    String size() {
        return orNothing(size.get());
    }

    String colour() {
        return orNothing(colour.get());
    }

    OptionalInt pieces() {
        return WholeNumber.parse(quantity.get());
    }

    boolean isEmpty() {
        return size() == null && colour() == null && quantity.get().isBlank();
    }

    String name() {
        return VariantRow.nameOf(size(), colour());
    }

    void clear() {
        size.set("");
        colour.set("");
        quantity.set("");
    }

    private static String orNothing(String typed) {
        return typed.isBlank() ? null : typed.trim();
    }
}
