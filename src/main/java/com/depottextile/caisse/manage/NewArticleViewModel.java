package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.NewProduct;
import com.depottextile.caisse.api.NewVariant;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.StockCorrection;
import com.depottextile.caisse.api.Variant;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Margin;
import com.depottextile.caisse.money.Money;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class NewArticleViewModel {

    public static final Named NONE = new Named(null, Texts.get("manage.nothing"));

    private static final int DIGITS = 10;

    private final ObservableList<Named> categories = FXCollections.observableArrayList(NONE);
    private final ObservableList<Named> brands = FXCollections.observableArrayList(NONE);
    private final StringProperty name = new SimpleStringProperty("");
    private final StringProperty reference = new SimpleStringProperty("");
    private final StringProperty description = new SimpleStringProperty("");
    private final StringProperty alertThreshold = new SimpleStringProperty("3");
    private final StringProperty purchasePrice = new SimpleStringProperty("");
    private final StringProperty salePrice = new SimpleStringProperty("");
    private final ObjectProperty<Named> category = new SimpleObjectProperty<>(NONE);
    private final ObjectProperty<Named> brand = new SimpleObjectProperty<>(NONE);
    private final StringProperty margin = new SimpleStringProperty(NONE.name());
    private final BooleanProperty loss = new SimpleBooleanProperty(false);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final VariantDrafts drafts = new VariantDrafts();
    private final SecureRandom random = new SecureRandom();
    private final CatalogApi api;
    private final Session session;
    private final UUID storeId;
    private final Executor background;
    private final Executor screen;
    private Consumer<UUID> created = productId -> { };

    public NewArticleViewModel(CatalogApi api, Session session, UUID storeId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.storeId = storeId;
        this.background = background;
        this.screen = screen;
        purchasePrice.addListener((property, before, now) -> computeMargin());
        salePrice.addListener((property, before, now) -> computeMargin());
    }

    public void whenCreated(Consumer<UUID> action) {
        created = action;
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

    public StringProperty referenceProperty() {
        return reference;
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

    public BooleanProperty busyProperty() {
        return busy;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public StringProperty noticeProperty() {
        return notice;
    }

    public VariantDrafts drafts() {
        return drafts;
    }

    public void load() {
        background.execute(() -> {
            try {
                List<Named> foundCategories = api.names(session, NameKind.CATEGORY);
                List<Named> foundBrands = api.names(session, NameKind.BRAND);
                screen.execute(() -> offer(foundCategories, foundBrands));
            } catch (ApiException refusal) {
                screen.execute(() -> refuse(refusal.getMessage()));
            }
        });
    }

    private void offer(List<Named> foundCategories, List<Named> foundBrands) {
        categories.addAll(foundCategories);
        brands.addAll(foundBrands);
    }

    public void fillMissingCodes() {
        drafts.fillMissingCodes(() -> HouseBarcode.next(() -> random.nextInt(DIGITS)));
    }

    public void create() {
        if (busy.get()) {
            return;
        }
        checked().ifPresent(asked -> {
            Map<String, Integer> stock = drafts.getRows().stream().collect(Collectors.toMap(
                    row -> key(row.size(), row.colour()), row -> WholeNumber.parseOrZero(row.stockProperty().get())
                            .orElse(0)));
            busy.set(true);
            background.execute(() -> send(asked, stock));
        });
    }

    private void computeMargin() {
        Optional<BigDecimal> bought = Money.parse(purchasePrice.get());
        Optional<BigDecimal> sold = Money.parse(salePrice.get());
        Optional<Margin> known = bought.flatMap(cost -> sold.map(price -> Margin.between(cost, price)));
        margin.set(known.map(Margin::describe).orElse(NONE.name()));
        loss.set(known.map(Margin::isLoss).orElse(false));
    }

    private Optional<NewProduct> checked() {
        Optional<BigDecimal> bought = Money.parse(purchasePrice.get());
        Optional<BigDecimal> sold = Money.parse(salePrice.get());
        OptionalInt threshold = WholeNumber.parse(alertThreshold.get());
        Optional<String> flaw = flawOfTheSheet(bought, sold, threshold).or(this::flawOfTheVariants);
        flaw.ifPresent(this::refuse);
        if (flaw.isPresent()) {
            return Optional.empty();
        }
        List<NewVariant> variants = drafts.getRows().stream()
                .map(row -> new NewVariant(row.size(), row.colour(), row.code())).collect(Collectors.toList());
        return Optional.of(new NewProduct(orNothing(reference.get()), name.get().trim(),
                orNothing(description.get()), category.get().id(), brand.get().id(), bought.get(), sold.get(),
                threshold.getAsInt(), variants));
    }

    private Optional<String> flawOfTheSheet(Optional<BigDecimal> bought, Optional<BigDecimal> sold,
            OptionalInt threshold) {
        List<String> flaws = new ArrayList<>();
        if (name.get().isBlank()) {
            flaws.add("manage.new.name-required");
        }
        if (bought.isEmpty()) {
            flaws.add("manage.new.purchase-invalid");
        }
        if (sold.isEmpty()) {
            flaws.add("manage.new.sale-invalid");
        }
        if (threshold.isEmpty()) {
            flaws.add("manage.new.threshold-invalid");
        }
        return flaws.stream().findFirst().map(Texts::get);
    }

    private Optional<String> flawOfTheVariants() {
        Optional<String> stock = drafts.getRows().stream()
                .filter(row -> WholeNumber.parseOrZero(row.stockProperty().get()).isEmpty())
                .findFirst().map(row -> Texts.get("manage.new.stock-invalid", row.name()));
        return stock.or(() -> drafts.codeTypedTwice().map(code -> Texts.get("manage.new.code-twice", code)));
    }

    private void send(NewProduct asked, Map<String, Integer> stock) {
        try {
            Product made = api.createProduct(session, asked);
            String trouble = troubleRecording(stock, made);
            screen.execute(() -> done(made, trouble));
        } catch (ApiException refusal) {
            screen.execute(() -> {
                busy.set(false);
                refuse(refusal.getMessage());
            });
        }
    }

    private String troubleRecording(Map<String, Integer> stock, Product made) {
        try {
            for (Variant variant : made.variants()) {
                int quantity = stock.getOrDefault(key(variant.size(), variant.colour()), 0);
                if (quantity > 0) {
                    api.correctStock(session, new StockCorrection(variant.id(), storeId, quantity,
                            Texts.get("manage.new.stock-reason")));
                }
            }
            return "";
        } catch (ApiException refusal) {
            return refusal.getMessage();
        }
    }

    private void done(Product made, String trouble) {
        busy.set(false);
        if (trouble.isEmpty()) {
            message.set("");
            notice.set(Texts.get("manage.new.created", made.name()));
        } else {
            refuse(Texts.get("manage.new.created-without-stock", made.name(), trouble));
        }
        created.accept(made.id());
    }

    private static String key(String size, String colour) {
        Map<String, String> both = new HashMap<>();
        both.put("size", size);
        both.put("colour", colour);
        return both.toString();
    }

    private static String orNothing(String typed) {
        return typed.isBlank() ? null : typed.trim();
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
