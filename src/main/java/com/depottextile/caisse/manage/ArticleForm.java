package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Margin;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class ArticleForm {

    public static final Named NONE = new Named(null, Texts.get("manage.nothing"));

    private final ObservableList<Named> categories = FXCollections.observableArrayList(NONE);
    private final ObservableList<Named> brands = FXCollections.observableArrayList(NONE);
    private final StringProperty name = new SimpleStringProperty("");
    private final StringProperty description = new SimpleStringProperty("");
    private final StringProperty alertThreshold = new SimpleStringProperty("3");
    private final StringProperty purchasePrice = new SimpleStringProperty("");
    private final StringProperty salePrice = new SimpleStringProperty("");
    private final ObjectProperty<Named> category = new SimpleObjectProperty<>(NONE);
    private final ObjectProperty<Named> brand = new SimpleObjectProperty<>(NONE);
    private final StringProperty margin = new SimpleStringProperty(NONE.name());
    private final BooleanProperty loss = new SimpleBooleanProperty(false);

    public ArticleForm() {
        purchasePrice.addListener((property, before, now) -> computeMargin());
        salePrice.addListener((property, before, now) -> computeMargin());
    }

    public ObservableList<Named> getCategories() {
        return categories;
    }

    public ObservableList<Named> getBrands() {
        return brands;
    }

    public StringProperty nameProperty() {
        return name;
    }

    public StringProperty descriptionProperty() {
        return description;
    }

    public StringProperty alertThresholdProperty() {
        return alertThreshold;
    }

    public StringProperty purchasePriceProperty() {
        return purchasePrice;
    }

    public StringProperty salePriceProperty() {
        return salePrice;
    }

    public ObjectProperty<Named> categoryProperty() {
        return category;
    }

    public ObjectProperty<Named> brandProperty() {
        return brand;
    }

    public StringProperty marginProperty() {
        return margin;
    }

    public BooleanProperty lossProperty() {
        return loss;
    }

    public void offer(List<Named> foundCategories, List<Named> foundBrands) {
        categories.setAll(afterNone(foundCategories));
        brands.setAll(afterNone(foundBrands));
    }

    public Optional<String> flaw() {
        List<String> flaws = new ArrayList<>();
        if (name.get().isBlank()) {
            flaws.add("manage.new.name-required");
        }
        if (Money.parse(purchasePrice.get()).isEmpty()) {
            flaws.add("manage.new.purchase-invalid");
        }
        if (Money.parse(salePrice.get()).isEmpty()) {
            flaws.add("manage.new.sale-invalid");
        }
        if (WholeNumber.parse(alertThreshold.get()).isEmpty()) {
            flaws.add("manage.new.threshold-invalid");
        }
        return flaws.stream().findFirst().map(Texts::get);
    }

    public String name() {
        return name.get().trim();
    }

    public String description() {
        return description.get().isBlank() ? null : description.get().trim();
    }

    public BigDecimal purchasePrice() {
        return Money.parse(purchasePrice.get()).orElseThrow();
    }

    public BigDecimal salePrice() {
        return Money.parse(salePrice.get()).orElseThrow();
    }

    public int alertThreshold() {
        return WholeNumber.parse(alertThreshold.get()).orElseThrow();
    }

    public UUID categoryId() {
        return idOf(category.get());
    }

    public UUID brandId() {
        return idOf(brand.get());
    }

    private static UUID idOf(Named chosen) {
        return chosen == null ? null : chosen.id();
    }

    private static List<Named> afterNone(List<Named> found) {
        List<Named> offered = new ArrayList<>(List.of(NONE));
        offered.addAll(found);
        return offered;
    }

    private void computeMargin() {
        Optional<BigDecimal> bought = Money.parse(purchasePrice.get());
        Optional<BigDecimal> sold = Money.parse(salePrice.get());
        Optional<Margin> known = bought.flatMap(cost -> sold.map(price -> Margin.between(cost, price)));
        margin.set(known.map(Margin::describe).orElse(NONE.name()));
        loss.set(known.map(Margin::isLoss).orElse(false));
    }
}
