package com.depottextile.caisse.manage;

import com.depottextile.caisse.api.ApiException;
import com.depottextile.caisse.api.CatalogApi;
import com.depottextile.caisse.api.Session;
import com.depottextile.caisse.api.ShelfLabel;
import com.depottextile.caisse.i18n.Texts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class LabelsViewModel {

    private static final int MOST_COPIES = 50;

    private final ObservableList<ShelfLabel> labels = FXCollections.observableArrayList();
    private final StringProperty copies = new SimpleStringProperty("1");
    private final StringProperty message = new SimpleStringProperty("");
    private final CatalogApi api;
    private final Session session;
    private final Executor background;
    private final Executor screen;

    public LabelsViewModel(CatalogApi api, Session session, Executor background, Executor screen) {
        this.api = api;
        this.session = session;
        this.background = background;
        this.screen = screen;
    }

    public ObservableList<ShelfLabel> getLabels() {
        return labels;
    }

    public StringProperty copiesProperty() {
        return copies;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public void load(UUID productId) {
        background.execute(() -> {
            try {
                List<ShelfLabel> found = api.labels(session, productId);
                screen.execute(() -> labels.setAll(found));
            } catch (ApiException refusal) {
                screen.execute(() -> refuse(refusal.getMessage()));
            }
        });
    }

    public Optional<List<List<ShelfLabel>>> pagesOf(int labelsPerPage) {
        OptionalInt wanted = WholeNumber.parse(copies.get());
        if (wanted.isEmpty() || wanted.getAsInt() < 1 || wanted.getAsInt() > MOST_COPIES) {
            refuse(Texts.get("manage.labels.copies-invalid", MOST_COPIES));
            return Optional.empty();
        }
        if (labels.isEmpty()) {
            refuse(Texts.get("manage.labels.none"));
            return Optional.empty();
        }
        List<ShelfLabel> all = labels.stream()
                .flatMap(label -> Collections.nCopies(wanted.getAsInt(), label).stream())
                .collect(Collectors.toList());
        List<List<ShelfLabel>> pages = new ArrayList<>();
        for (int first = 0; first < all.size(); first += labelsPerPage) {
            pages.add(List.copyOf(all.subList(first, Math.min(first + labelsPerPage, all.size()))));
        }
        return Optional.of(pages);
    }

    public static String describe(ShelfLabel label) {
        return Stream.of(label.size(), label.colour(), label.productReference()).filter(Objects::nonNull)
                .collect(Collectors.joining(" · "));
    }

    private void refuse(String reason) {
        message.set("");
        message.set(reason);
    }
}
