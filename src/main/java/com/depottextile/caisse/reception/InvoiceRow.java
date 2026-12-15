package com.depottextile.caisse.reception;

import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.WholeNumber;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.Optional;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public final class InvoiceRow {

    private final StringProperty label = new SimpleStringProperty("");
    private final StringProperty brand = new SimpleStringProperty("");
    private final StringProperty category = new SimpleStringProperty("");
    private final StringProperty quantity = new SimpleStringProperty("");
    private final StringProperty price = new SimpleStringProperty("");
    private final BooleanProperty doubtful = new SimpleBooleanProperty(false);

    InvoiceRow() {
        quantity.addListener((property, before, now) -> doubtful.set(false));
        price.addListener((property, before, now) -> doubtful.set(false));
    }

    public StringProperty labelProperty() {
        return label;
    }

    public StringProperty brandProperty() {
        return brand;
    }

    public StringProperty categoryProperty() {
        return category;
    }

    public StringProperty quantityProperty() {
        return quantity;
    }

    public StringProperty priceProperty() {
        return price;
    }

    public BooleanProperty doubtfulProperty() {
        return doubtful;
    }

    boolean isEmpty() {
        return label.get().isBlank() && brand.get().isBlank() && quantity.get().isBlank() && price.get().isBlank();
    }

    int pieces() {
        return WholeNumber.parse(quantity.get()).orElse(0);
    }

    Optional<BigDecimal> amount() {
        return Money.parse(price.get());
    }

    String name() {
        return label.get().isBlank() ? brand.get().trim() : label.get().trim();
    }

    Optional<String> flaw() {
        if (doubtful.get()) {
            return Optional.of(Texts.get("invoice.row.doubtful", name()));
        }
        if (brand.get().isBlank()) {
            return Optional.of(Texts.get("invoice.row.brand-required"));
        }
        if (pieces() < 1) {
            return Optional.of(Texts.get("invoice.row.quantity-required", name()));
        }
        return amount().isPresent() ? Optional.empty()
                : Optional.of(Texts.get("invoice.row.price-required", name()));
    }
}
