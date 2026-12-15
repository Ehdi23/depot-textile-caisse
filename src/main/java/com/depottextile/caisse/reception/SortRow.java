package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ProductSummary;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.manage.VariantRow;
import com.depottextile.caisse.manage.WholeNumber;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public final class SortRow {

    public static final ProductSummary NEW_ARTICLE = new ProductSummary(null, null, Texts.get("sort.row.new"), null,
            null, null, true, 0, 0);

    private final ObjectProperty<ProductSummary> article = new SimpleObjectProperty<>(NEW_ARTICLE);
    private final StringProperty name = new SimpleStringProperty("");
    private final StringProperty size = new SimpleStringProperty("");
    private final StringProperty colour = new SimpleStringProperty("");
    private final StringProperty purchasePrice = new SimpleStringProperty("");
    private final StringProperty salePrice = new SimpleStringProperty("");
    private final StringProperty quantity = new SimpleStringProperty("");

    public ObjectProperty<ProductSummary> articleProperty() {
        return article;
    }

    public StringProperty nameProperty() {
        return name;
    }

    public StringProperty sizeProperty() {
        return size;
    }

    public StringProperty colourProperty() {
        return colour;
    }

    public StringProperty purchasePriceProperty() {
        return purchasePrice;
    }

    public StringProperty salePriceProperty() {
        return salePrice;
    }

    public StringProperty quantityProperty() {
        return quantity;
    }

    public boolean isNew() {
        return article.get() == null || article.get().id() == null;
    }

    boolean isEmpty() {
        return isNew() && name.get().isBlank() && quantity.get().isBlank();
    }

    int pieces() {
        return WholeNumber.parse(quantity.get()).orElse(0);
    }

    String label() {
        String what = isNew() ? name.get().trim() : article.get().name();
        return what + " · " + VariantRow.nameOf(orNothing(size.get()), orNothing(colour.get()));
    }

    String target() {
        String what = isNew() ? "new:" + name.get().trim() : "known:" + article.get().id();
        return (what + "|" + size.get().trim() + "|" + colour.get().trim()).toLowerCase(Locale.ROOT);
    }

    Optional<String> flaw() {
        Optional<String> flaw = isNew() ? flawOfANewArticle() : Optional.empty();
        return flaw.isPresent() || pieces() >= 1 ? flaw
                : Optional.of(Texts.get("sort.row.quantity-required", label()));
    }

    private Optional<String> flawOfANewArticle() {
        if (name.get().isBlank()) {
            return Optional.of(Texts.get("sort.row.name-required"));
        }
        if (Money.parse(salePrice.get()).filter(price -> price.signum() > 0).isEmpty()) {
            return Optional.of(Texts.get("sort.row.sale-required", name.get().trim()));
        }
        return Money.parseOrNothing(purchasePrice.get()).isEmpty()
                ? Optional.of(Texts.get("sort.row.purchase-invalid", name.get().trim())) : Optional.empty();
    }

    BigDecimal purchase() {
        return purchasePrice.get().isBlank() ? null : Money.parse(purchasePrice.get()).orElseThrow();
    }

    static String orNothing(String typed) {
        return typed.isBlank() ? null : typed.trim();
    }
}
