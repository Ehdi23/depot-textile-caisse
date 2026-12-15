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
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;

public class NewArticleViewModel {

    public static final Named NONE = ArticleForm.NONE;

    private static final int DIGITS = 10;

    private final ArticleForm form = new ArticleForm();
    private final StringProperty reference = new SimpleStringProperty("");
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
    }

    public void whenCreated(Consumer<UUID> action) {
        created = action;
    }

    public ObservableList<Named> getCategories() {
        return form.getCategories();
    }

    public ObservableList<Named> getBrands() {
        return form.getBrands();
    }

    public StringProperty nameProperty() {
        return form.nameProperty();
    }

    public StringProperty referenceProperty() {
        return reference;
    }

    public StringProperty descriptionProperty() {
        return form.descriptionProperty();
    }

    public StringProperty alertThresholdProperty() {
        return form.alertThresholdProperty();
    }

    public StringProperty purchasePriceProperty() {
        return form.purchasePriceProperty();
    }

    public StringProperty salePriceProperty() {
        return form.salePriceProperty();
    }

    public ObjectProperty<Named> categoryProperty() {
        return form.categoryProperty();
    }

    public ObjectProperty<Named> brandProperty() {
        return form.brandProperty();
    }

    public StringProperty marginProperty() {
        return form.marginProperty();
    }

    public BooleanProperty lossProperty() {
        return form.lossProperty();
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

    public ArticleForm form() {
        return form;
    }

    public VariantDrafts drafts() {
        return drafts;
    }

    public void load() {
        background.execute(() -> {
            try {
                List<Named> foundCategories = api.names(session, NameKind.CATEGORY);
                List<Named> foundBrands = api.names(session, NameKind.BRAND);
                screen.execute(() -> form.offer(foundCategories, foundBrands));
            } catch (ApiException refusal) {
                screen.execute(() -> refuse(refusal.getMessage()));
            }
        });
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

    private Optional<NewProduct> checked() {
        Optional<String> flaw = form.flaw().or(this::flawOfTheVariants);
        flaw.ifPresent(this::refuse);
        if (flaw.isPresent()) {
            return Optional.empty();
        }
        List<NewVariant> variants = drafts.getRows().stream()
                .map(row -> new NewVariant(row.size(), row.colour(), row.code())).collect(Collectors.toList());
        return Optional.of(new NewProduct(orNothing(reference.get()), form.name(), form.description(),
                form.categoryId(), form.brandId(), form.purchasePrice(), form.salePrice(), form.alertThreshold(),
                variants));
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
