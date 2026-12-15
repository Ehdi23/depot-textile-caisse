package com.depottextile.caisse.reception;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.InvoiceFile;
import com.depottextile.caisse.api.ReceptionApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.i18n.Texts;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

public class InvoiceFileViewModel {

    private final IntegerProperty pages = new SimpleIntegerProperty(0);
    private final IntegerProperty page = new SimpleIntegerProperty(0);
    private final ObjectProperty<byte[]> picture = new SimpleObjectProperty<>();
    private final StringProperty place = new SimpleStringProperty("");
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty message = new SimpleStringProperty("");
    private final StringProperty notice = new SimpleStringProperty("");
    private final ReceptionApi api;
    private final Session session;
    private final Executor background;
    private final Executor screen;
    private UUID receptionId;
    private Consumer<InvoiceFile> read = file -> { };

    public InvoiceFileViewModel(ReceptionApi api, Session session, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.background = background;
        this.screen = screen;
    }

    public void whenRead(Consumer<InvoiceFile> action) {
        read = action;
    }

    public IntegerProperty pagesProperty() {
        return pages;
    }

    public IntegerProperty pageProperty() {
        return page;
    }

    public ObjectProperty<byte[]> pictureProperty() {
        return picture;
    }

    public StringProperty placeProperty() {
        return place;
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

    public void open(UUID id) {
        receptionId = id;
        forget();
        background.execute(() -> {
            try {
                Optional<InvoiceFile> found = api.invoiceFile(session, id);
                screen.execute(() -> found.ifPresent(this::show));
            } catch (ApiException refusal) {
                screen.execute(() -> refuse(refusal.getMessage()));
            }
        });
    }

    public void drop(Path file) {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        background.execute(() -> {
            try {
                InvoiceFile stored = api.uploadInvoice(session, receptionId, file);
                screen.execute(() -> stored(stored));
            } catch (ApiException refusal) {
                screen.execute(() -> refused(refusal.getMessage()));
            }
        });
    }

    public void nextPage() {
        turnTo(page.get() + 1);
    }

    public void previousPage() {
        turnTo(page.get() - 1);
    }

    private void stored(InvoiceFile stored) {
        busy.set(false);
        message.set("");
        show(stored);
        if (stored.wasRead()) {
            say(Texts.get("invoice.file.read", stored.lines().size()));
        } else if (stored.hasNoReader()) {
            say(Texts.get("invoice.file.no-reader"));
        } else {
            refuse(Texts.get("invoice.file.unread"));
        }
        read.accept(stored);
    }

    private void show(InvoiceFile file) {
        pages.set(file.pages());
        turnTo(1);
    }

    private void turnTo(int wanted) {
        if (wanted < 1 || wanted > pages.get()) {
            return;
        }
        page.set(wanted);
        place.set(Texts.get("invoice.file.page", wanted, pages.get()));
        UUID asked = receptionId;
        background.execute(() -> {
            try {
                byte[] drawn = api.invoicePage(session, asked, wanted);
                screen.execute(() -> showPicture(asked, wanted, drawn));
            } catch (ApiException refusal) {
                screen.execute(() -> refuse(refusal.getMessage()));
            }
        });
    }

    private void showPicture(UUID asked, int wanted, byte[] drawn) {
        if (asked.equals(receptionId) && wanted == page.get()) {
            picture.set(drawn);
        }
    }

    private void forget() {
        pages.set(0);
        page.set(0);
        place.set("");
        picture.set(null);
    }

    private void refused(String reason) {
        busy.set(false);
        refuse(reason);
    }

    private void say(String said) {
        notice.set("");
        notice.set(said);
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
