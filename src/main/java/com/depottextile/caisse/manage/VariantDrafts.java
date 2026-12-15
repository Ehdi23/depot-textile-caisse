package com.depottextile.caisse.manage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

public class VariantDrafts {

    private final ObservableList<String> sizes = FXCollections.observableArrayList();
    private final ObservableList<String> colours = FXCollections.observableArrayList();
    private final ObservableList<VariantDraft> rows = FXCollections.observableArrayList();

    public VariantDrafts() {
        rebuild();
    }

    public ObservableList<String> getSizes() {
        return sizes;
    }

    public ObservableList<String> getColours() {
        return colours;
    }

    public ObservableList<VariantDraft> getRows() {
        return rows;
    }

    public boolean addSize(String typed) {
        return add(sizes, typed);
    }

    public boolean addColour(String typed) {
        return add(colours, typed);
    }

    public void removeSize(String size) {
        sizes.remove(size);
        rebuild();
    }

    public void removeColour(String colour) {
        colours.remove(colour);
        rebuild();
    }

    public void fillMissingCodes(Supplier<String> codes) {
        rows.stream().filter(row -> row.code() == null).forEach(row -> row.barcodeProperty().set(codes.get()));
    }

    public Optional<String> codeTypedTwice() {
        Set<String> seen = new HashSet<>();
        return rows.stream().map(VariantDraft::code).filter(Objects::nonNull).filter(code -> !seen.add(code))
                .findFirst();
    }

    private boolean add(ObservableList<String> values, String typed) {
        String value = typed == null ? "" : typed.trim();
        if (value.isEmpty() || values.stream().anyMatch(value::equalsIgnoreCase)) {
            return false;
        }
        values.add(value);
        rebuild();
        return true;
    }

    private void rebuild() {
        List<VariantDraft> wanted = new ArrayList<>();
        for (String size : orNone(sizes)) {
            for (String colour : orNone(colours)) {
                wanted.add(known(size, colour));
            }
        }
        rows.setAll(wanted);
    }

    private static List<String> orNone(List<String> values) {
        return values.isEmpty() ? Collections.singletonList(null) : values;
    }

    private VariantDraft known(String size, String colour) {
        return rows.stream()
                .filter(row -> Objects.equals(row.size(), size) && Objects.equals(row.colour(), colour))
                .findFirst().orElseGet(() -> new VariantDraft(size, colour));
    }
}
