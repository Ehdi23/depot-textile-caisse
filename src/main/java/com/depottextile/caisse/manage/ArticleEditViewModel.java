package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.NameKind;
import com.depottextile.caisse.api.Named;
import com.depottextile.caisse.api.NewVariant;
import com.depottextile.caisse.api.Product;
import com.depottextile.caisse.api.ProductEdit;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.StockCorrection;
import com.depottextile.caisse.api.Variant;
import com.depottextile.caisse.i18n.Texts;
import com.depottextile.caisse.money.Money;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class ArticleEditViewModel {

    private final ArticleForm form = new ArticleForm();
    private final BooleanProperty active = new SimpleBooleanProperty(true);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final CatalogApi api;
    private final Session session;
    private final UUID storeId;
    private final Executor background;
    private final Executor screen;
    private Runnable done = () -> { };

    public ArticleEditViewModel(CatalogApi api, Session session, UUID storeId, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.storeId = storeId;
        this.background = background;
        this.screen = screen;
    }

    public void whenDone(Runnable action) {
        done = action;
    }

    public ArticleForm form() {
        return form;
    }

    public BooleanProperty activeProperty() {
        return active;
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

    public void edit(Product product) {
        form.nameProperty().set(product.name());
        form.descriptionProperty().set(product.description() == null ? "" : product.description());
        form.purchasePriceProperty().set(Money.typed(product.purchasePrice()));
        form.salePriceProperty().set(Money.typed(product.salePrice()));
        form.alertThresholdProperty().set(String.valueOf(product.alertThreshold()));
        form.categoryProperty().set(orNone(product.category()));
        form.brandProperty().set(orNone(product.brand()));
        active.set(product.active());
        background.execute(this::readNames);
    }

    public void save(Product product) {
        Optional<String> flaw = form.flaw();
        flaw.ifPresent(this::refuse);
        if (flaw.isPresent()) {
            return;
        }
        ProductEdit edit = new ProductEdit(form.name(), form.description(), form.categoryId(), form.brandId(),
                form.purchasePrice(), form.salePrice(), form.alertThreshold(), active.get());
        boolean repriced = edit.salePrice().compareTo(product.salePrice()) != 0;
        work(() -> api.updateProduct(session, product.id(), edit),
                Texts.get(repriced ? "manage.edit.saved-price" : "manage.edit.saved"));
    }

    public void addVariant(Product product, NewVariant typed) {
        NewVariant variant = new NewVariant(orNothing(typed.size()), orNothing(typed.colour()),
                orNothing(typed.barcode()));
        work(() -> api.addVariant(session, product.id(), variant), Texts.get("manage.variant.added"));
    }

    public void changeVariant(Product product, Variant typed) {
        List<UUID> onSale = product.variants().stream().filter(Variant::active).map(Variant::id)
                .collect(Collectors.toList());
        boolean stopsTheLastOne = !typed.active() && product.active() && onSale.equals(List.of(typed.id()));
        if (stopsTheLastOne) {
            refuse(Texts.get("manage.variant.last-one"));
            return;
        }
        Variant variant = new Variant(typed.id(), typed.sku(), orNothing(typed.size()), orNothing(typed.colour()),
                orNothing(typed.barcode()), typed.active());
        work(() -> api.updateVariant(session, product.id(), variant), Texts.get("manage.variant.saved"));
    }

    public void correct(VariantRow row, String counted, String reason) {
        OptionalInt quantity = WholeNumber.parse(counted);
        String why = orNothing(reason);
        if (quantity.isEmpty()) {
            refuse(Texts.get("manage.stock.counted-invalid"));
        } else if (why == null) {
            refuse(Texts.get("manage.stock.reason-required"));
        } else if (quantity.getAsInt() == row.quantity()) {
            finished(Texts.get("manage.stock.same"));
        } else {
            StockCorrection correction = new StockCorrection(row.variant().id(), storeId, quantity.getAsInt(), why);
            work(() -> api.correctStock(session, correction), Texts.get("manage.stock.corrected"));
        }
    }

    private void readNames() {
        try {
            List<Named> categories = api.names(session, NameKind.CATEGORY);
            List<Named> brands = api.names(session, NameKind.BRAND);
            screen.execute(() -> form.offer(categories, brands));
        } catch (ApiException refusal) {
            screen.execute(() -> refuse(refusal.getMessage()));
        }
    }

    private void work(Runnable change, String said) {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        background.execute(() -> {
            try {
                change.run();
                screen.execute(() -> finished(said));
            } catch (ApiException refusal) {
                screen.execute(() -> refused(refusal.getMessage()));
            }
        });
    }

    private void finished(String said) {
        busy.set(false);
        message.set("");
        notice.set("");
        notice.set(said);
        done.run();
    }

    private void refused(String reason) {
        busy.set(false);
        refuse(reason);
    }

    private static Named orNone(Named named) {
        return named == null ? ArticleForm.NONE : named;
    }

    private static String orNothing(String typed) {
        return typed == null || typed.isBlank() ? null : typed.trim();
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
